package dev.wasmo.brevity.gradle

import javax.inject.Inject
import org.gradle.api.Action
import org.gradle.api.InvalidUserDataException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinMultiplatformPluginWrapper

/**
 * Compile the `.wit` files in `src/commonMain/wit` and the [BrevityExtension.ociPackages] to
 * Kotlin, and add that Kotlin to this project.
 */
@Suppress("unused") // Registered as a Gradle plugin.
class BrevityPlugin @Inject constructor(
  private val objects: ObjectFactory,
): Plugin<Project> {
  override fun apply(project: Project) {
    val wkgConfigProperty = objects.fileProperty()
    val witInput = project.layout.projectDirectory.dir("src/commonMain/wit")

    val wkgFetchTask = project.tasks.register<WkgFetchTask>("wkgFetch") {
      witInputDirectory.set(witInput)
      configToml.set(wkgConfigProperty)
    }

    val wkgGetTask = project.tasks.register<WkgGetTask>("wkgGet") {
      witInputDirectory.set(witInput)
      configToml.set(wkgConfigProperty)
    }

    val generateKotlinTask = project.tasks.register<BrevityTask>("brevityGenerateKotlin") {
      val cliConfiguration = try {
        project.configurations.create("cliConfiguration") {
          isCanBeResolved = true
        }.also { cliConfiguration ->
          project.dependencies {
            cliConfiguration(project.brevityDependency("brevity-cli"))
          }
        }
      } catch (_: InvalidUserDataException) {
        // This configuration already exists.
        project.configurations.named("cliConfiguration")
      }

      classpath.setFrom(cliConfiguration)
      dependsOn(wkgFetchTask)
      inputWitPackageDirectories.from(witInput)
      inputWitPackageDirectories.from(wkgGetTask)
      outputKotlinCommonMain.value(project.layout.buildDirectory.dir("brevity/commonMain"))
      outputKotlinWasmWasiMain.value(project.layout.buildDirectory.dir("brevity/wasmWasiMain"))
      outputKotlinJvmMain.value(project.layout.buildDirectory.dir("brevity/jvmMain"))
    }

    // We need afterEvaluate {} because the Kotlin Multiplatform plugin is fragile to the order that
    // source sets are created:
    //   "The source set 'jvmMain' is already created
    //    and conflicts with the compilation 'main'."
    project.afterEvaluate {
      @OptIn(ExperimentalKotlinGradlePluginApi::class)
      project.plugins.withType<KotlinMultiplatformPluginWrapper> {
        val kotlin = project.extensions.getByName("kotlin") as KotlinMultiplatformExtension
        kotlin.apply {
          sourceSets.commonMain {
            generatedKotlin.srcDir(generateKotlinTask.map { it.outputKotlinCommonMain })
          }
          sourceSets.wasmWasiMain {
            generatedKotlin.srcDir(generateKotlinTask.map { it.outputKotlinWasmWasiMain })
          }
          sourceSets.jvmMain {
            generatedKotlin.srcDir(generateKotlinTask.map { it.outputKotlinJvmMain })
          }
        }
      }
    }

    project.extensions.add(
      BrevityExtension::class.java,
      "brevity",
      RealBrevityExtension(wkgConfigProperty, wkgGetTask, generateKotlinTask) {
        val wkgPublishTask = project.tasks.register<WkgPublishTask>("wkgPublish") {
          witInputDirectory.set(witInput)
          configToml.set(wkgConfigProperty)
        }
        RealBrevityPublishExtension(wkgPublishTask)
      },
    )
  }

  /**
   * Returns either an internal project dependency (when running within Brevity's own build), or a
   * regular Maven dependency otherwise.
   */
  internal fun Project.brevityDependency(artifactId: String): Any {
    return when {
      extensions.findByName("brevityBuild") != null -> project(":$artifactId")
      else -> "dev.wasmo.brevity:$artifactId:$BREVITY_VERSION"
    }
  }
}

internal class RealBrevityExtension(
  override val config: RegularFileProperty,
  private val wkgGetTask: TaskProvider<WkgGetTask>,
  private val generateKotlinTask: TaskProvider<BrevityTask>,
  publishExtension: () -> BrevityExtension.BrevityPublishExtension,
) : BrevityExtension {
  override val ociPackages: ListProperty<String>
    get() = wkgGetTask.get().ociPackages
  override val worlds: ListProperty<String>
    get() = generateKotlinTask.get().worlds
  override val customTypeMappings: MapProperty<String, String>
    get() = generateKotlinTask.get().customTypeMappings
  override val exceptionTypes: SetProperty<String>
    get() = generateKotlinTask.get().exceptionTypes

  private val publishExtension: BrevityExtension.BrevityPublishExtension by lazy {
    publishExtension()
  }

  override fun publish(action: Action<in BrevityExtension.BrevityPublishExtension>) {
    action.execute(publishExtension)
  }
}

internal class RealBrevityPublishExtension(
  private val wkgPublishTask: TaskProvider<WkgPublishTask>,
): BrevityExtension.BrevityPublishExtension {
  override val isWorkspace: Property<Boolean>
    get() = wkgPublishTask.get().inputIsWorkspace
}
