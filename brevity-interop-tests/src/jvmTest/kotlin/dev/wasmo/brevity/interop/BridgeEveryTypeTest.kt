package dev.wasmo.brevity.interop

import dev.wasmo.brevity.Identifier
import dev.wasmo.brevity.Orientation.Import
import dev.wasmo.brevity.interop.CallingMechanism.Async
import kotlin.test.Test
import org.junit.runner.RunWith

/**
 * Confirm that we can transmit a value of each type through three code paths:
 *
 *  * As a parameter (flattened if it encodes to at most 16 core values)
 *  * As a parameter with padding, to force it to not be flattened
 *  * As a return value (flattened if it encodes to at most 1 core value)
 */
@RunWith(BrevityTesterRunner::class)
class BridgeEveryTypeTest {
  private val workspace = BrevityTesterWorkspace(name = this.javaClass.simpleName)

  @Test
  fun booleans() = BrevityExecutionTester(
    workspace = workspace,
    name = "booleans",
    types = listOf(
      SampleType(
        id = Identifier("bool"),
        witType = "bool",
        kotlinType = "Boolean",
        rustType = "bool",
        values = listOf(
          SampleValue(kotlin = "false", rust = "false"),
          SampleValue(kotlin = "true", rust = "true"),
        ),
      ),
    ),
  )

  @Test
  fun integerTypes() = BrevityExecutionTester(
    workspace = workspace,
    name = "integers",
    types = listOf(
      SampleType(
        id = Identifier("s8"),
        witType = "s8",
        kotlinType = "Byte",
        rustType = "i8",
        values = listOf(
          SampleValue(kotlin = "0.toByte()", rust = "0"),
          SampleValue(kotlin = "kotlin.Byte.MIN_VALUE", rust = "i8::MIN"),
          SampleValue(kotlin = "kotlin.Byte.MAX_VALUE", rust = "i8::MAX"),
        ),
      ),
      SampleType(
        id = Identifier("s16"),
        witType = "s16",
        kotlinType = "Short",
        rustType = "i16",
        values = listOf(
          SampleValue(kotlin = "0.toShort()", rust = "0"),
          SampleValue(kotlin = "kotlin.Short.MIN_VALUE", rust = "i16::MIN"),
          SampleValue(kotlin = "kotlin.Short.MAX_VALUE", rust = "i16::MAX"),
        ),
      ),
      SampleType(
        id = Identifier("s32"),
        witType = "s32",
        kotlinType = "Int",
        rustType = "i32",
        values = listOf(
          SampleValue(kotlin = "0", rust = "0"),
          SampleValue(kotlin = "5", rust = "5"),
          SampleValue(kotlin = "kotlin.Int.MIN_VALUE", rust = "i32::MIN"),
          SampleValue(kotlin = "kotlin.Int.MAX_VALUE", rust = "i32::MAX"),
        ),
      ),
      SampleType(
        id = Identifier("s64"),
        witType = "s64",
        kotlinType = "Long",
        rustType = "i64",
        values = listOf(
          SampleValue(kotlin = "0L", rust = "0"),
          SampleValue(kotlin = "5L", rust = "5"),
          SampleValue(kotlin = "kotlin.Long.MIN_VALUE", rust = "i64::MIN"),
          SampleValue(kotlin = "kotlin.Long.MAX_VALUE", rust = "i64::MAX"),
        ),
      ),
      SampleType(
        id = Identifier("u8"),
        witType = "u8",
        kotlinType = "UByte",
        rustType = "u8",
        values = listOf(
          SampleValue(kotlin = "5.toUByte()", rust = "5"),
          SampleValue(kotlin = "kotlin.UByte.MIN_VALUE", rust = "u8::MIN"),
          SampleValue(kotlin = "kotlin.UByte.MAX_VALUE", rust = "u8::MAX"),
        ),
      ),
      SampleType(
        id = Identifier("u16"),
        witType = "u16",
        kotlinType = "UShort",
        rustType = "u16",
        values = listOf(
          SampleValue(kotlin = "5.toUShort()", rust = "5"),
          SampleValue(kotlin = "kotlin.UShort.MIN_VALUE", rust = "u16::MIN"),
          SampleValue(kotlin = "kotlin.UShort.MAX_VALUE", rust = "u16::MAX"),
        ),
      ),
      SampleType(
        id = Identifier("u32"),
        witType = "u32",
        kotlinType = "UInt",
        rustType = "u32",
        values = listOf(
          SampleValue(kotlin = "5U", rust = "5"),
          SampleValue(kotlin = "kotlin.UInt.MIN_VALUE", rust = "u32::MIN"),
          SampleValue(kotlin = "kotlin.UInt.MAX_VALUE", rust = "u32::MAX"),
        ),
      ),
      SampleType(
        id = Identifier("u64"),
        witType = "u64",
        kotlinType = "ULong",
        rustType = "u64",
        values = listOf(
          SampleValue(kotlin = "5UL", rust = "5"),
          SampleValue(kotlin = "kotlin.ULong.MIN_VALUE", rust = "u64::MIN"),
          SampleValue(kotlin = "kotlin.ULong.MAX_VALUE", rust = "u64::MAX"),
        ),
      ),
    ),
  )

  @Test
  fun floatingPointTypes() = BrevityExecutionTester(
    workspace = workspace,
    name = "floatingPoints",
    types = listOf(
      SampleType(
        id = Identifier("f32"),
        compareAsString = true,
        witType = "f32",
        kotlinType = "Float",
        rustType = "f32",
        values = listOf(
          SampleValue(kotlin = "0.0f", rust = "0.0"),
          SampleValue(kotlin = "-0.0f", rust = "-0.0"),
          SampleValue(kotlin = "0.5f", rust = "0.5"),
          SampleValue(kotlin = "1.17549435E-38f", rust = "f32::MIN_POSITIVE"),
          SampleValue(kotlin = "kotlin.Float.MIN_VALUE", rust = "f32::from_bits(1)"),
          SampleValue(kotlin = "kotlin.Float.MAX_VALUE", rust = "f32::MAX"),
          SampleValue(kotlin = "kotlin.Float.POSITIVE_INFINITY", rust = "f32::INFINITY"),
          SampleValue(kotlin = "kotlin.Float.NEGATIVE_INFINITY", rust = "f32::NEG_INFINITY"),
          SampleValue(kotlin = "kotlin.Float.NaN", rust = "f32::NAN"),
        ),
      ),
      SampleType(
        id = Identifier("f64"),
        compareAsString = true,
        witType = "f64",
        kotlinType = "Double",
        rustType = "f64",
        values = listOf(
          SampleValue(kotlin = "0.0", rust = "0.0"),
          SampleValue(kotlin = "-0.0", rust = "-0.0"),
          SampleValue(kotlin = "0.5", rust = "0.5"),
          SampleValue(kotlin = "2.2250738585072014e-308", rust = "f64::MIN_POSITIVE"),
          SampleValue(kotlin = "kotlin.Double.MIN_VALUE", rust = "f64::from_bits(1)"),
          SampleValue(kotlin = "kotlin.Double.MAX_VALUE", rust = "f64::MAX"),
          SampleValue(kotlin = "kotlin.Double.POSITIVE_INFINITY", rust = "f64::INFINITY"),
          SampleValue(kotlin = "kotlin.Double.NEGATIVE_INFINITY", rust = "f64::NEG_INFINITY"),
          SampleValue(kotlin = "kotlin.Double.NaN", rust = "f64::NAN"),
        ),
      ),
    ),
  )

  @Test
  fun characterTypes() = BrevityExecutionTester(
    workspace = workspace,
    name = "characterTypes",
    types = listOf(
      SampleType(
        id = Identifier("string"),
        witType = "string",
        kotlinType = "String",
        rustType = "String",
        values = listOf(
          SampleValue(kotlin = "\"hello\"", rust = "\"hello\""),
          SampleValue(kotlin = "\"\"", rust = "\"\""),
          SampleValue(kotlin = "\"abc\\u0000def\"", rust = "\"abc\\u{0000}def\""),
          SampleValue(kotlin = "\"\uD83C\uDF69\"", rust = "\"\uD83C\uDF69\""),
        ),
        borrowRustValue = { "&($it)" },
      ),
      SampleType(
        id = Identifier("char"),
        witType = "char",
        kotlinType = "Int",
        rustType = "char",
        values = listOf(
          SampleValue(kotlin = "'a'.code", rust = "'a'"),
          SampleValue(kotlin = "'b'.code", rust = "'b'"),
        ),
      ),
    ),
    predicate = {
      // stream<char> is not supported; use stream<u8> and an encoding instead.
      !isStreamOfChar
    },
  )

  private val TestFunction.isStreamOfChar: Boolean
    get() = type.id == Identifier("char") && passingMechanism == PassingMechanism.Stream

  @Test
  fun enums() = BrevityExecutionTester(
    workspace = workspace,
    name = "enums",
    rawWitTypeDeclarations = """
      |enum shaker {
      |  salt,
      |  pepper,
      |}
      |enum max-byte-enum {
      |  ${List(256) { "v$it" }.joinToString(separator = ",")}
      |}
      |enum min-short-enum {
      |  ${List(257) { "v$it" }.joinToString(separator = ",")}
      |}
      """.trimMargin(),
    rawWitUseStatements = """
      |use types.{shaker, max-byte-enum, min-short-enum};
      |
      """.trimMargin(),
    types = listOf(
      SampleType(
        id = Identifier("shaker"),
        witType = "shaker",
        kotlinType = "wit.brevity.testing.Shaker",
        rustType = "bindings::Shaker",
        values = listOf(
          SampleValue(
            kotlin = "wit.brevity.testing.Shaker.Salt",
            rust = "bindings::Shaker::Salt"
          ),
          SampleValue(
            kotlin = "wit.brevity.testing.Shaker.Pepper",
            rust = "bindings::Shaker::Pepper"
          ),
        ),
      ),
      SampleType(
        id = Identifier("max-byte-enum"),
        witType = "max-byte-enum",
        kotlinType = "wit.brevity.testing.MaxByteEnum",
        rustType = "bindings::MaxByteEnum",
        values = listOf(
          SampleValue(
            kotlin = "wit.brevity.testing.MaxByteEnum.V0",
            rust = "bindings::MaxByteEnum::V0"
          ),
          SampleValue(
            kotlin = "wit.brevity.testing.MaxByteEnum.V255",
            rust = "bindings::MaxByteEnum::V255"
          ),
        ),
      ),
      SampleType(
        id = Identifier("min-short-enum"),
        witType = "min-short-enum",
        kotlinType = "wit.brevity.testing.MinShortEnum",
        rustType = "bindings::MinShortEnum",
        values = listOf(
          SampleValue(
            kotlin = "wit.brevity.testing.MinShortEnum.V0",
            rust = "bindings::MinShortEnum::V0"
          ),
          SampleValue(
            kotlin = "wit.brevity.testing.MinShortEnum.V255",
            rust = "bindings::MinShortEnum::V255"
          ),
          SampleValue(
            kotlin = "wit.brevity.testing.MinShortEnum.V256",
            rust = "bindings::MinShortEnum::V256"
          ),
        ),
      ),
    ),
  )

  @Test
  fun options() = BrevityExecutionTester(
    workspace = workspace,
    name = "options",
    types = listOf(
      SampleType(
        id = Identifier("option-bool"),
        witType = "option<bool>",
        kotlinType = "Boolean?",
        rustType = "Option<bool>",
        values = listOf(
          SampleValue(kotlin = "null", rust = "None"),
          SampleValue(kotlin = "false", rust = "Some(false)"),
          SampleValue(kotlin = "true", rust = "Some(true)"),
        ),
      ),
      SampleType(
        id = Identifier("option-f64"),
        witType = "option<f64>",
        kotlinType = "Double?",
        rustType = "Option<f64>",
        values = listOf(
          SampleValue(kotlin = "null", rust = "None"),
          SampleValue(kotlin = "0.0", rust = "Some(0.0)"),
          SampleValue(kotlin = "0.5", rust = "Some(0.5)"),
          SampleValue(kotlin = "2.2250738585072014e-308", rust = "Some(f64::MIN_POSITIVE)"),
          SampleValue(kotlin = "kotlin.Double.MIN_VALUE", rust = "Some(f64::from_bits(1))"),
          SampleValue(kotlin = "kotlin.Double.MAX_VALUE", rust = "Some(f64::MAX)"),
          SampleValue(kotlin = "kotlin.Double.POSITIVE_INFINITY", rust = "Some(f64::INFINITY)"),
          SampleValue(
            kotlin = "kotlin.Double.NEGATIVE_INFINITY",
            rust = "Some(f64::NEG_INFINITY)"
          ),
        ),
      ),
      SampleType(
        id = Identifier("option-string"),
        witType = "option<string>",
        kotlinType = "String?",
        rustType = "Option<String>",
        values = listOf(
          SampleValue(kotlin = "null", rust = "None"),
          SampleValue(kotlin = "\"hello\"", rust = "Some(\"hello\".to_string())"),
          SampleValue(kotlin = "\"\"", rust = "Some(\"\".to_string())"),
          SampleValue(
            kotlin = "\"abc\\u0000def\"",
            rust = "Some(\"abc\\u{0000}def\".to_string())"
          ),
          SampleValue(kotlin = "\"\uD83C\uDF69\"", rust = "Some(\"\uD83C\uDF69\".to_string())"),
        ),
        borrowRustValue = { "($it).as_deref()" },
      ),
    ),
  )

  @Test
  fun lists() = BrevityExecutionTester(
    workspace = workspace,
    name = "lists",
    types = listOf(
      SampleType(
        id = Identifier("list-bool"),
        kotlinEqualityMethod = "contentEquals",
        witType = "list<bool>",
        kotlinType = "BooleanArray",
        rustType = "Vec<bool>",
        values = listOf(
          SampleValue(kotlin = "booleanArrayOf()", rust = "vec![]"),
          SampleValue(kotlin = "booleanArrayOf(false)", rust = "vec![false]"),
          SampleValue(kotlin = "booleanArrayOf(true)", rust = "vec![true]"),
          SampleValue(
            kotlin = "booleanArrayOf(true, false, true)",
            rust = "vec![true, false, true]"
          ),
        ),
        borrowRustValue = { "&($it)" },
      ),
      SampleType(
        id = Identifier("list-u8"),
        witType = "list<u8>",
        kotlinType = "okio.ByteString",
        rustType = "Vec<u8>",
        values = listOf(
          SampleValue(kotlin = "okio.ByteString.EMPTY", rust = "vec![]"),
          SampleValue(kotlin = "okio.ByteString.of(0.toByte())", rust = "vec![0]"),
          SampleValue(
            kotlin = "okio.ByteString.of(0.toByte(), 127.toByte(), 128.toByte(), 255.toByte())",
            rust = "vec![0, 127, 128, 255]"),
          SampleValue(
            kotlin = "okio.ByteString.of(*ByteArray(4096) { it.toByte() })",
            rust = "((0..4096).map(|i| i as u8).collect::<Vec<u8>>())"
          ),
        ),
        borrowRustValue = { "&($it)" },
      ),
      SampleType(
        id = Identifier("list-s32"),
        kotlinEqualityMethod = "contentEquals",
        witType = "list<s32>",
        kotlinType = "IntArray",
        rustType = "Vec<i32>",
        values = listOf(
          SampleValue(kotlin = "intArrayOf()", rust = "vec![]"),
          SampleValue(kotlin = "intArrayOf(0, 5)", rust = "vec![0, 5]"),
          SampleValue(
            kotlin = "intArrayOf(kotlin.Int.MIN_VALUE, kotlin.Int.MAX_VALUE)",
            rust = "vec![i32::MIN, i32::MAX]"
          ),
          SampleValue(
            kotlin = "IntArray(100) { i -> i + 32767  }",
            rust = "((32767..=32866).collect::<Vec<i32>>())"
          ),
        ),
        borrowRustValue = { "&($it)" },
      ),
      SampleType(
        id = Identifier("list-s64"),
        kotlinEqualityMethod = "contentEquals",
        witType = "list<s64>",
        kotlinType = "LongArray",
        rustType = "Vec<i64>",
        values = listOf(
          SampleValue(kotlin = "longArrayOf()", rust = "vec![]"),
          SampleValue(kotlin = "longArrayOf(0L, 5L)", rust = "vec![0, 5]"),
          SampleValue(
            kotlin = "longArrayOf(kotlin.Long.MIN_VALUE, kotlin.Long.MAX_VALUE)",
            rust = "vec![i64::MIN, i64::MAX]"
          ),
          SampleValue(
            kotlin = "LongArray(100) { i -> i + 2147483647L }",
            rust = "((2147483647..=2147483746).collect::<Vec<i64>>())"
          ),
        ),
        borrowRustValue = { "&($it)" },
      ),
      SampleType(
        id = Identifier("list-f64"),
        kotlinEqualityMethod = "contentEquals",
        witType = "list<f64>",
        kotlinType = "DoubleArray",
        rustType = "Vec<f64>",
        values = listOf(
          SampleValue(kotlin = "doubleArrayOf()", rust = "vec![]"),
          SampleValue(kotlin = "doubleArrayOf(0.0, -0.0, 0.5)", rust = "vec![0.0, -0.0, 0.5]"),
          SampleValue(
            kotlin = "doubleArrayOf(2.2250738585072014e-308)",
            rust = "vec![f64::MIN_POSITIVE]"
          ),
          SampleValue(
            kotlin = "doubleArrayOf(kotlin.Double.MIN_VALUE, kotlin.Double.MAX_VALUE)",
            rust = "vec![f64::from_bits(1), f64::MAX]",
          ),
          SampleValue(
            kotlin = "doubleArrayOf(kotlin.Double.POSITIVE_INFINITY, kotlin.Double.NEGATIVE_INFINITY)",
            rust = "vec![f64::INFINITY, f64::NEG_INFINITY]"
          ),
        ),
        borrowRustValue = { "&($it)" },
      ),
      SampleType(
        id = Identifier("list-string"),
        witType = "list<string>",
        kotlinType = "List<String>",
        rustType = "Vec<String>",
        values = listOf(
          SampleValue(kotlin = "listOf<String>()", rust = "vec![] as Vec<String>"),
          SampleValue(
            kotlin = "listOf(\"hello\", \"world\")",
            rust = "[\"hello\", \"world\"].map(String::from).to_vec()"
          ),
          SampleValue(
            kotlin = "listOf(\"\", \"abc\\u0000def\", \"\uD83C\uDF69\")",
            rust = "[\"\", \"abc\\u{0000}def\", \"\uD83C\uDF69\"].map(String::from).to_vec()"
          ),
        ),
        borrowRustValue = { "&($it)" },
      ),
    ),
  )

  @Test
  fun sizedLists() = BrevityExecutionTester(
    workspace = workspace,
    name = "sizedLists",
    types = listOf(
      SampleType(
        id = Identifier("sized-list-bool"),
        witType = "list<bool,2>",
        kotlinType = "List<Boolean>",
        rustType = "[bool; 2]",
        values = listOf(
          SampleValue(kotlin = "listOf(false, false)", rust = "[false, false]"),
          SampleValue(kotlin = "listOf(true, true)", rust = "[true, true]"),
          SampleValue(kotlin = "listOf(true, false)", rust = "[true, false]"),
        ),
      ),
      SampleType(
        id = Identifier("sized-list-u32"),
        witType = "list<u32, 2>",
        kotlinType = "List<UInt>",
        rustType = "[u32; 2]",
        values = listOf(
          SampleValue(kotlin = "listOf(0U, 5U)", rust = "[0, 5]"),
          SampleValue(
            kotlin = "listOf(kotlin.UInt.MIN_VALUE, kotlin.UInt.MAX_VALUE)",
            rust = "[u32::MIN, u32::MAX]"
          ),
        ),
      ),
      SampleType(
        id = Identifier("sized-list-string"),
        witType = "list<string, 2>",
        kotlinType = "List<String>",
        rustType = "[String; 2]",
        values = listOf(
          SampleValue(
            kotlin = "listOf(\"hello\", \"world\")",
            rust = "[\"hello\", \"world\"].map(String::from)"
          ),
          SampleValue(
            kotlin = "listOf(\"\", \"abc\\u0000def\")",
            rust = "[\"\", \"abc\\u{0000}def\"].map(String::from)"
          ),
          SampleValue(
            kotlin = "listOf(\"emoji\", \"\uD83C\uDF69\")",
            rust = "[\"emoji\", \"\uD83C\uDF69\"].map(String::from)"
          ),
        ),
      ),
      SampleType(
        id = Identifier("large-sized-list-s32"),
        witType = "list<s32, 18>",
        kotlinType = "List<Int>",
        rustType = "[i32; 18]",
        values = listOf(
          SampleValue(
            kotlin = "List(18) { i -> i }",
            rust = "(std::array::from_fn(|i| i as i32))"
          ),
        ),
      ),
      SampleType(
        id = Identifier("fixed-list-padding"),
        witType = "list<tuple<bool, s32>, 3>",
        kotlinType = "List<Pair<Boolean, Int>>",
        rustType = "[(bool, i32); 3]",
        values = listOf(
          SampleValue(
            kotlin = "listOf(true to 12, false to 6, true to kotlin.Int.MAX_VALUE)",
            rust = "[(true, 12), (false, 6), (true, 2147483647)]"
          ),
          SampleValue(
            kotlin = "listOf(false to 1, true to 2, true to 3)",
            rust = "[(false, 1), (true, 2), (true, 3)]"
          ),
        ),
      ),
    ),
    predicate = {
      when {
        // Several cases are disabled here due to a bug in wit-bindgen
        // https://github.com/bytecodealliance/wit-bindgen/issues/1728
        !functionParent.isWorld -> false
        callingMechanism == Async && type.id == Identifier("sized-list-string") -> false
        orientation == Import && type.id == Identifier("sized-list-string") -> false
        // wit-bindgen panics on sized-lists + async + import.
        // https://github.com/bytecodealliance/wit-bindgen/issues/1744
        callingMechanism == Async && orientation == Import -> false
        else -> true
      }
    },
  )

  @Test
  fun flags(): BrevityExecutionTester {
    val enumSizes = listOf(
      1, // min byte
      8, // max byte
      9, // min short
      16, // max short
      17, // min int
      32, // max int
    )
    return BrevityExecutionTester(
      workspace = workspace,
      name = "flags",
      rawWitTypeDeclarations = enumSizes.joinToString(separator = "\n") { story ->
        """
        |flags elevator-${story}-story {
        |  ${List(story) { "floor-${it + 1}-chosen" }.joinToString(separator = ",")}
        |}
        |
        """.trimMargin()
      },
      rawWitUseStatements = """
        |use types.{${enumSizes.joinToString { "elevator-$it-story" }}};
        |
        """.trimMargin(),
      types = enumSizes.map { i ->
        SampleType(
          id = Identifier("elevator-$i-story"),
          witType = "elevator-$i-story",
          kotlinType = "wit.brevity.testing.Elevator${i}Story",
          rustType = "bindings::Elevator${i}Story",
          values = buildList {
            // All `true`
            add(
              SampleValue(
                kotlin = "wit.brevity.testing.Elevator${i}Story(${
                  List(i) { "true" }.joinToString(separator = ",")
                })",
                rust = List(i) { floor -> "bindings::Elevator${i}Story::FLOOR_${floor + 1}_CHOSEN" }.joinToString(
                  separator = " | ",
                ),
              ),
            )
            // All `false`.
            add(
              SampleValue(
                kotlin = "wit.brevity.testing.Elevator${i}Story(${
                  List(i) { "false" }.joinToString(separator = ",")
                })",
                rust = "bindings::Elevator${i}Story::empty()",
              ),
            )
            if (i > 1) {
              // Even floors
              add(
                SampleValue(
                  kotlin = "wit.brevity.testing.Elevator${i}Story(${
                    List(i) { if (it % 2 == 1) "true" else "false" }.joinToString(separator = ",")
                  })",
                  rust = List(i / 2) { floor -> "bindings::Elevator${i}Story::FLOOR_${(floor + 1) * 2}_CHOSEN" }.joinToString(
                    separator = " | ",
                  ),
                ),
              )
              // Odd floors
              add(
                SampleValue(
                  kotlin = "wit.brevity.testing.Elevator${i}Story(${
                    List(i) { if (it % 2 == 0) "true" else "false" }.joinToString(separator = ",")
                  })",
                  rust = List((i + 1) / 2) { floor -> "bindings::Elevator${i}Story::FLOOR_${((floor + 1) * 2) - 1}_CHOSEN" }.joinToString(
                    separator = " | ",
                  ),
                ),
              )
            }
          },
        )
      },
    )
  }

  @Test
  fun typeAliases() = BrevityExecutionTester(
    workspace = workspace,
    name = "typeAliases",
    rawWitTypeDeclarations = """
      |type email-address = string;
      """.trimMargin(),
    rawWitUseStatements = """
      |use types.{email-address};
      |
      """.trimMargin(),
    types = listOf(
      SampleType(
        id = Identifier("email-address"),
        witType = "email-address",
        kotlinType = "wit.brevity.testing.EmailAddress",
        rustType = "bindings::EmailAddress",
        values = listOf(
          SampleValue(
            kotlin = "wit.brevity.testing.EmailAddress(\"hello@wasmo.com\")",
            rust = "\"hello@wasmo.com\"",
          ),
          SampleValue(
            kotlin = "wit.brevity.testing.EmailAddress(\"noreply@wasmo.com\")",
            rust = "\"noreply@wasmo.com\"",
          ),
        ),
        borrowRustValue = { "&($it)" },
      ),
    ),
  )

  @Test
  fun tuples() = BrevityExecutionTester(
    workspace = workspace,
    name = "tuples",
    rawWitTypeDeclarations = """
      |enum colour-space {
      |  srgb,
      |  linear-srgb,
      |  display-p3,
      |}
      """.trimMargin(),
    rawWitUseStatements = """
      |use types.{colour-space};
      |
      """.trimMargin(),
    types = listOf(
      SampleType(
        id = Identifier("pair-s8-bool"),
        witType = "tuple<s8, bool>",
        kotlinType = "Pair<Byte, Boolean>",
        rustType = "(i8, bool)",
        values = listOf(
          SampleValue(kotlin = "Pair(0.toByte(), false)", rust = "(0, false)"),
          SampleValue(kotlin = "Pair(5.toByte(), false)", rust = "(5, false)"),
          SampleValue(kotlin = "Pair(kotlin.Byte.MIN_VALUE, true)", rust = "(i8::MIN, true)"),
          SampleValue(kotlin = "Pair(kotlin.Byte.MAX_VALUE, true)", rust = "(i8::MAX, true)"),
        ),
      ),
      SampleType(
        id = Identifier("triple-s32-u64-char"),
        witType = "tuple<s32, u64, char>",
        kotlinType = "Triple<Int, ULong, Int>",
        rustType = "(i32, u64, char)",
        values = listOf(
          SampleValue(kotlin = "Triple(0, 0UL, 'a'.code)", rust = "(0, 0, 'a')"),
          SampleValue(kotlin = "Triple(5, 5UL, 'b'.code)", rust = "(5, 5, 'b')"),
          SampleValue(
            kotlin = "Triple(kotlin.Int.MIN_VALUE, kotlin.ULong.MIN_VALUE, 'c'.code)",
            rust = "(i32::MIN, u64::MIN, 'c')",
          ),
          SampleValue(
            kotlin = "Triple(kotlin.Int.MAX_VALUE, kotlin.ULong.MAX_VALUE, 'z'.code)",
            rust = "(i32::MAX, u64::MAX, 'z')",
          ),
        ),
      ),
      SampleType(
        id = Identifier("quad-3d-named-vertices"),
        witType = "tuple<string, f64, f64, f64>",
        kotlinType = "dev.wasmo.brevity.Quad<String, Double, Double, Double>",
        rustType = "(String, f64, f64, f64)",
        values = listOf(
          SampleValue(
            kotlin = "dev.wasmo.brevity.Quad(\"Origin\", 0.0, 0.0, 0.0)",
            rust = "(\"Origin\".to_string(), 0.0, 0.0, 0.0)"
          ),
          SampleValue(
            kotlin = "dev.wasmo.brevity.Quad(\"\uD83D\uDCC8\", 0.5, 0.5, 0.5)",
            rust = "(\"\uD83D\uDCC8\".to_string(), 0.5, 0.5, 0.5)"
          ),
          SampleValue(
            kotlin = "dev.wasmo.brevity.Quad(\"To the\\u0000 fences\", 2.2250738585072014e-308, kotlin.Double.MIN_VALUE, kotlin.Double.MAX_VALUE)",
            rust = "(\"To the\\u{0000} fences\".to_string(), f64::MIN_POSITIVE, f64::from_bits(1), f64::MAX)",
          ),
          SampleValue(
            kotlin = "dev.wasmo.brevity.Quad(\"\", kotlin.Double.POSITIVE_INFINITY, kotlin.Double.NEGATIVE_INFINITY, kotlin.Double.POSITIVE_INFINITY)",
            rust = "(\"\".to_string(), f64::INFINITY, f64::NEG_INFINITY, f64::INFINITY)",
          ),
        ),
        borrowRustValue = { "(($it).0.as_str(), ($it).1, ($it).2, ($it).3)" },
      ),
      SampleType(
        id = Identifier("five-ubytes"),
        witType = "tuple<u8, u8, u8, u8, u8>",
        kotlinType = "List<UByte>",
        rustType = "(u8, u8, u8, u8, u8)",
        values = listOf(
          SampleValue(
            kotlin = "listOf(0.toUByte(), 0.toUByte(), 0.toUByte(), 0.toUByte(), 0.toUByte())",
            rust = "(0, 0, 0, 0, 0)",
          ),
          SampleValue(
            kotlin = "listOf(255.toUByte(), 255.toUByte(), 255.toUByte(), 255.toUByte(), 255.toUByte())",
            rust = "(255, 255, 255, 255, 255)",
          ),
          SampleValue(
            kotlin = "listOf(2.toUByte(), 4.toUByte(), 8.toUByte(), 16.toUByte(), 32.toUByte())",
            rust = "(2, 4, 8, 16, 32)",
          ),
        ),
      ),
      SampleType(
        id = Identifier("quintuple-colour-space"),
        witType = "tuple<u8, u8, u8, u8, colour-space>",
        kotlinType = "List<*>",
        rustType = "(u8, u8, u8, u8, bindings::ColourSpace)",
        values = listOf(
          SampleValue(
            kotlin = "listOf(0.toUByte(), 0.toUByte(), 0.toUByte(), 255.toUByte(), wit.brevity.testing.ColourSpace.Srgb)",
            rust = "(0, 0, 0, 255, bindings::ColourSpace::Srgb)",
          ),
          SampleValue(
            kotlin = "listOf(255.toUByte(), 255.toUByte(), 255.toUByte(), 255.toUByte(), wit.brevity.testing.ColourSpace.LinearSrgb)",
            rust = "(255, 255, 255, 255, bindings::ColourSpace::LinearSrgb)",
          ),
          SampleValue(
            kotlin = "listOf(128.toUByte(), 128.toUByte(), 0.toUByte(), 128.toUByte(), wit.brevity.testing.ColourSpace.DisplayP3)",
            rust = "(128, 128, 0, 128, bindings::ColourSpace::DisplayP3)",
          ),
        ),
      ),
    ),
  )

  @Test
  fun maps() = BrevityExecutionTester(
    workspace = workspace,
    name = "maps",
    types = listOf(
      SampleType(
        id = Identifier("dictionary"),
        witType = "map<string, string>",
        kotlinType = "Map<String, String>",
        rustType = "std::collections::BTreeMap<String, String>",
        values = listOf(
          SampleValue(
            kotlin = "mapOf<String, String>()",
            rust = "std::collections::BTreeMap::new()",
          ),
          SampleValue(
            kotlin = "mapOf(\"hello\" to \"world\", \"foo\" to \"bar\")",
            rust = "std::collections::BTreeMap::from([(\"foo\".to_string(), \"bar\".to_string()), (\"hello\".to_string(), \"world\".to_string())])",
          ),
          SampleValue(
            kotlin = "mapOf(\"\" to \"nothing\", \"abc\\u0000def\" to \"code point\\u0000 zero!\", \"\uD83C\uDF69\" to \"sugary \uD83C\uDF69s\")",
            rust = "std::collections::BTreeMap::from([(\"\uD83C\uDF69\".to_string(), \"sugary \uD83C\uDF69s\".to_string()), (\"abc\\u{0000}def\".to_string(), \"code point\\u{0000} zero!\".to_string()), (\"\".to_string(), \"nothing\".to_string())])",
          ),
        ),
        borrowRustValue = { "&($it)" },
      ),
      SampleType(
        id = Identifier("bool-map"),
        witType = "map<bool, string>",
        kotlinType = "Map<Boolean, String>",
        rustType = "std::collections::BTreeMap<bool, String>",
        values = listOf(
          SampleValue(
            kotlin = "mapOf<Boolean, String>()",
            rust = "std::collections::BTreeMap::new()",
          ),
          SampleValue(
            kotlin = "mapOf(true to \"let's go\")",
            rust = "std::collections::BTreeMap::from([(true, \"let's go\".to_string())])",
          ),
          SampleValue(
            kotlin = "mapOf(true to \"affirmative\", false to \"\")",
            rust = "std::collections::BTreeMap::from([(true, \"affirmative\".to_string()), (false, \"\".to_string())])",
          ),
        ),
        borrowRustValue = { "&($it)" },
      ),
      SampleType(
        id = Identifier("byte-to-ulong"),
        witType = "map<s8, u64>",
        kotlinType = "Map<Byte, ULong>",
        rustType = "std::collections::BTreeMap<i8, u64>",
        values = listOf(
          SampleValue(
            kotlin = "mapOf<Byte, ULong>()",
            rust = "std::collections::BTreeMap::new()",
          ),
          SampleValue(
            kotlin = "mapOf(kotlin.Byte.MIN_VALUE to kotlin.ULong.MIN_VALUE, kotlin.Byte.MAX_VALUE to kotlin.ULong.MAX_VALUE)",
            rust = "std::collections::BTreeMap::from([(i8::MIN, u64::MIN), (i8::MAX, u64::MAX)])",
          ),
          SampleValue(
            kotlin = "mapOf((-1).toByte() to 1UL, 1.toByte() to 2UL, 0.toByte() to 3UL)",
            rust = "std::collections::BTreeMap::from([(-1, 1), (1, 2), (0, 3)])",
          ),
        ),
        borrowRustValue = { "&($it)" },
      ),
      SampleType(
        id = Identifier("ulong-to-byte"),
        witType = "map<u64, s8>",
        kotlinType = "Map<ULong, Byte>",
        rustType = "std::collections::BTreeMap<u64, i8>",
        values = listOf(
          SampleValue(
            kotlin = "mapOf<ULong, Byte>()",
            rust = "std::collections::BTreeMap::new()",
          ),
          SampleValue(
            kotlin = "mapOf(kotlin.ULong.MIN_VALUE to kotlin.Byte.MIN_VALUE, kotlin.ULong.MAX_VALUE to kotlin.Byte.MAX_VALUE)",
            rust = "std::collections::BTreeMap::from([(u64::MIN, i8::MIN), (u64::MAX, i8::MAX)])",
          ),
          SampleValue(
            kotlin = "mapOf(1UL to (-1).toByte(), 2UL to 1.toByte(), 3UL to 0.toByte())",
            rust = "std::collections::BTreeMap::from([(1, -1), (2, 1), (3, 0)])",
          ),
        ),
        borrowRustValue = { "&($it)" },
      ),
      SampleType(
        id = Identifier("char-to-uint"),
        witType = "map<char, u32>",
        kotlinType = "Map<Int, UInt>",
        rustType = "std::collections::BTreeMap<char, u32>",
        values = listOf(
          SampleValue(kotlin = "mapOf<Int, UInt>()", rust = "std::collections::BTreeMap::new()",),
          SampleValue(
            kotlin = "mapOf(0 to 0U, 'a'.code to 5U, 0x1F369 to kotlin.UInt.MAX_VALUE, 0x10FFFF to 1U)",
            rust = "std::collections::BTreeMap::from([('\\u{0}',0), ('a', 5), ('\\u{1F369}', u32::MAX), ('\\u{10FFFF}', 1)])",
          ),
          SampleValue(
            kotlin = "mapOf('x'.code to 1U, 'y'.code to 2U)",
            rust = "std::collections::BTreeMap::from([('x', 1), ('y', 2)])",
          ),
        ),
        borrowRustValue = { "&($it)" },
      ),
      SampleType(
        id = Identifier("uint-to-optional-string"),
        witType = "map<u32, option<string>>",
        kotlinType = "Map<UInt, String?>",
        rustType = "std::collections::BTreeMap<u32, Option<String>>",
        values = listOf(
          SampleValue(
            kotlin = "mapOf<UInt, String?>()",
            rust = "std::collections::BTreeMap::new()",
          ),
          SampleValue(
            kotlin = "mapOf(kotlin.UInt.MIN_VALUE to null, kotlin.UInt.MAX_VALUE to \"max\")",
            rust = "std::collections::BTreeMap::from([(u32::MIN, None), (u32::MAX, Some(\"max\".to_string()))])",
          ),
          SampleValue(
            kotlin = "mapOf(1U to \"one\", 2U to null, 3U to \"\")",
            rust = "std::collections::BTreeMap::from([(1, Some(\"one\".to_string())), (2, None), (3, Some(\"\".to_string()))])",
          ),
        ),
        borrowRustValue = { "&($it)" },
      ),
      SampleType(
        id = Identifier("nested-dictionary"),
        witType = "map<string, map<string, u32>>",
        kotlinType = "Map<String, Map<String, UInt>>",
        rustType = "std::collections::BTreeMap<String, std::collections::BTreeMap<String, u32>>",
        values = listOf(
          SampleValue(
            kotlin = "mapOf<String, Map<String, UInt>>()",
            rust = "std::collections::BTreeMap::new()",
          ),
          SampleValue(
            kotlin = "mapOf(\"empty\" to mapOf<String, UInt>(), \"full\" to mapOf(\"a\" to 1U, \"b\" to 2U))",
            rust = "std::collections::BTreeMap::from([" +
              "(\"empty\".to_string(), std::collections::BTreeMap::new()), " +
              "(\"full\".to_string(), std::collections::BTreeMap::from([(\"a\".to_string(), 1),(\"b\".to_string(), 2)]))" +
              "])",
          ),
          SampleValue(
            kotlin = "mapOf(\"solo\" to mapOf(\"z\" to kotlin.UInt.MAX_VALUE), \"\" to mapOf(\"\" to 0U))",
            rust = "std::collections::BTreeMap::from([" +
              "(\"solo\".to_string(), std::collections::BTreeMap::from([(\"z\".to_string(), u32::MAX)])), " +
              "(\"\".to_string(), std::collections::BTreeMap::from([(\"\".to_string(), 0)]))" +
              "])",
          ),
        ),
        borrowRustValue = { "&($it)" },
      ),
    ),
  )

  @Test
  fun alignment() = BrevityExecutionTester(
    workspace = workspace,
    name = "alignment",
    rawWitTypeDeclarations = """
      |record donut { name: string, sprinkles: bool }
      |record order { rush: bool, donut: donut, count: u8 }
      |
      """.trimMargin(),
    rawWitUseStatements = """
      |use types.{donut, order};
      |
      """.trimMargin(),
    types = listOf(
      SampleType(
        id = Identifier("checklist-internal-padding"),
        witType = "list<tuple<bool, string>>",
        kotlinType = "List<Pair<Boolean, String>>",
        rustType = "Vec<(bool, String)>",
        values = listOf(
          SampleValue(
            kotlin = "listOf<Pair<Boolean, String>>()",
            rust = "vec![] as Vec<(bool, String)>"
          ),
          SampleValue(
            kotlin = "listOf(true to \"preheat the fryer\", false to \"glaze the \uD83C\uDF69s\")",
            rust = "vec![(true, \"preheat the fryer\".to_string()), (false, \"glaze the \uD83C\uDF69s\".to_string())]"
          ),
          SampleValue(
            kotlin = "listOf(true to \"turn off the fryer\",  true to \"turn off the \uD83D\uDCA1s\", false to \"\uD83D\uDD12 the \uD83D\uDEAA\")",
            rust = "vec![(true, \"turn off the fryer\".to_string()), (true, \"turn off the \uD83D\uDCA1s\".to_string()), (false, \"\uD83D\uDD12 the \uD83D\uDEAA\".to_string())]"
          ),
        ),
        borrowRustValue = { "&($it)" }
      ),
      SampleType(
        id = Identifier("menu-trailing-padding"),
        witType = "list<tuple<string, f64, bool>>",
        kotlinType = "List<Triple<String, Double, Boolean>>",
        rustType = "Vec<(String, f64, bool)>",
        values = listOf(
          SampleValue(
            kotlin = "listOf<Triple<String, Double, Boolean>>()",
            rust = "vec![] as Vec<(String, f64, bool)>"
          ),
          SampleValue(
            kotlin = "listOf(Triple(\"Maple Dip\", 1.99, true), Triple(\"Pink Sprinkle\", 9.99, false))",
            rust = "vec![(\"Maple Dip\".to_string(), 1.99, true), (\"Pink Sprinkle\".to_string(), 9.99, false)]"
          ),
          SampleValue(
            kotlin = "listOf(Triple(\"\uD83C\uDF69\", 0.99, true), Triple(\"Coffee\", 1.50, true), Triple(\"Latte\", 4.99, false))",
            rust = "vec![(\"\uD83C\uDF69\".to_string(), 0.99, true), (\"Coffee\".to_string(), 1.50, true), (\"Latte\".to_string(), 4.99, false)]"
          ),
        ),
        borrowRustValue = { "&($it)" }
      ),
      SampleType(
        id = Identifier("log-variant-padding"),
        witType = "list<option<f64>>",
        kotlinType = "List<Double?>",
        rustType = "Vec<Option<f64>>",
        values = listOf(
          SampleValue(kotlin = "listOf<Double?>()", rust = "vec![] as Vec<Option<f64>>"),
          SampleValue(
            kotlin = "listOf(180.1, null, 176.0)",
            rust = "vec![Some(180.1), None, Some(176.0)]"
          ),
          SampleValue(kotlin = "listOf(null, 190.25)", rust = "vec![None, Some(190.25)]"),
        ),
        borrowRustValue = { "&($it)" }
      ),
      SampleType(
        id = Identifier("order-nested-offset"),
        witType = "order",
        kotlinType = "wit.brevity.testing.Order",
        rustType = "bindings::Order",
        values = listOf(
          SampleValue(
            kotlin = "wit.brevity.testing.Order( rush = false, donut = wit.brevity.testing.Donut( name = \"Maple Dip\", sprinkles = false ), count = 6.toUByte())",
            rust = "(bindings::Order{ rush: false, donut: bindings::Donut{ name: \"Maple Dip\".to_string(), sprinkles: false }, count: 6 })"
          ),
          SampleValue(
            kotlin = "wit.brevity.testing.Order( rush = true, donut = wit.brevity.testing.Donut( name = \"Pink Sprinkle\", sprinkles = true ), count = 12.toUByte())",
            rust = "(bindings::Order{ rush: true, donut: bindings::Donut{ name: \"Pink Sprinkle\".to_string(), sprinkles: true }, count: 12 })"
          ),
          SampleValue(
            kotlin = "wit.brevity.testing.Order( rush = false, donut = wit.brevity.testing.Donut( name = \"Vanilla\", sprinkles = true ), count = 1.toUByte())",
            rust = "(bindings::Order{ rush: false, donut: bindings::Donut{ name: \"Vanilla\".to_string(), sprinkles: true }, count: 1 })"
          ),
          SampleValue(
            kotlin = "wit.brevity.testing.Order( rush = true, donut = wit.brevity.testing.Donut( name = \"Boston Cream\", sprinkles = false ), count = 2.toUByte())",
            rust = "(bindings::Order{ rush: true, donut: bindings::Donut{ name: \"Boston Cream\".to_string(), sprinkles: false }, count: 2 })"
          ),
        ),
        borrowRustValue = { "&($it)" }
      ),
    )
  )

  @Test
  fun results() = BrevityExecutionTester(
    workspace = workspace,
    name = "results",
    types = listOf(
      SampleType(
        id = Identifier("result-units"),
        witType = "result",
        kotlinType = "dev.wasmo.brevity.Result<*, *>",
        rustType = "Result<(), ()>",
        values = listOf(
          SampleValue(kotlin = "dev.wasmo.brevity.Result.Error<Unit, Unit>(Unit)", rust = "std::result::Result::Err(())"),
          SampleValue(kotlin = "dev.wasmo.brevity.Result.Ok<Unit, Unit>(Unit)", rust = "std::result::Result::Ok(())"),
        ),
      ),
      SampleType(
        id = Identifier("result-s32-unit"),
        witType = "result<s32>",
        kotlinType = "dev.wasmo.brevity.Result<Int, *>",
        rustType = "Result<i32, ()>",
        values = listOf(
          SampleValue(kotlin = "dev.wasmo.brevity.Result.Error<Int, Unit>(Unit)", rust = "std::result::Result::Err(())"),
          SampleValue(kotlin = "dev.wasmo.brevity.Result.Ok<Int, Unit>(0)", rust = "std::result::Result::Ok(0)"),
          SampleValue(kotlin = "dev.wasmo.brevity.Result.Ok<Int, Unit>(kotlin.Int.MIN_VALUE)", rust = "std::result::Result::Ok(i32::MIN)"),
          SampleValue(kotlin = "dev.wasmo.brevity.Result.Ok<Int, Unit>(kotlin.Int.MAX_VALUE)", rust = "std::result::Result::Ok(i32::MAX)"),
        ),
      ),
      SampleType(
        id = Identifier("result-unit-string"),
        witType = "result<_, string>",
        kotlinType = "dev.wasmo.brevity.Result<*, String>",
        rustType = "Result<(), String>",
        values = listOf(
          SampleValue(kotlin = "dev.wasmo.brevity.Result.Error<Unit, String>(\"\")", rust = "std::result::Result::Err(\"\".to_string())"),
          SampleValue(kotlin = "dev.wasmo.brevity.Result.Error<Unit, String>(\"Out of \uD83C\uDF69s.\")", rust = "std::result::Result::Err(\"Out of \uD83C\uDF69s.\".to_string())"),
          SampleValue(kotlin = "dev.wasmo.brevity.Result.Ok<Unit, String>(Unit)", rust = "std::result::Result::Ok(())"),
        ),
        borrowRustValue = { "$it.as_ref().map_err(|e| e.as_str()).copied()" }
      ),
      SampleType(
        id = Identifier("result-s32-string"),
        witType = "result<s32, string>",
        kotlinType = "dev.wasmo.brevity.Result<Int, String>",
        rustType = "Result<i32, String>",
        values = listOf(
          SampleValue(kotlin = "dev.wasmo.brevity.Result.Error<Int, String>(\"\")", rust = "std::result::Result::Err(\"\".to_string())"),
          SampleValue(kotlin = "dev.wasmo.brevity.Result.Error<Int, String>(\"Too many sprinkles.\")", rust = "std::result::Result::Err(\"Too many sprinkles.\".to_string())"),
          SampleValue(kotlin = "dev.wasmo.brevity.Result.Ok<Int, String>(5)", rust = "std::result::Result::Ok(5)"),
          SampleValue(kotlin = "dev.wasmo.brevity.Result.Ok<Int, String>(kotlin.Int.MIN_VALUE)", rust = "std::result::Result::Ok(i32::MIN)"),
          SampleValue(kotlin = "dev.wasmo.brevity.Result.Ok<Int, String>(kotlin.Int.MAX_VALUE)", rust = "std::result::Result::Ok(i32::MAX)"),
        ),
        borrowRustValue = { "$it.as_ref().map_err(|e| e.as_str()).copied()" }
      ),
      SampleType(
        id = Identifier("result-u8-u64"),
        witType = "result<u8, u64>",
        kotlinType = "dev.wasmo.brevity.Result<UByte, ULong>",
        rustType = "Result<u8, u64>",
        values = listOf(
          SampleValue(kotlin = "dev.wasmo.brevity.Result.Error<UByte, ULong>(kotlin.ULong.MIN_VALUE)", rust = "std::result::Result::Err(u64::MIN)"),
          SampleValue(kotlin = "dev.wasmo.brevity.Result.Error<UByte, ULong>(kotlin.ULong.MAX_VALUE)", rust = "std::result::Result::Err(u64::MAX)"),
          SampleValue(kotlin = "dev.wasmo.brevity.Result.Ok<UByte, ULong>(kotlin.UByte.MIN_VALUE)", rust = "std::result::Result::Ok(u8::MIN)"),
          SampleValue(kotlin = "dev.wasmo.brevity.Result.Ok<UByte, ULong>(kotlin.UByte.MAX_VALUE)", rust = "std::result::Result::Ok(u8::MAX)"),
        ),
      ),
      SampleType(
        id = Identifier("result-nested"),
        witType = "result<result<f32, s64>, f64>",
        kotlinType = "dev.wasmo.brevity.Result<dev.wasmo.brevity.Result<Float, Long>, Double>",
        rustType = "Result<Result<f32, i64>, f64>",
        values = listOf(
          SampleValue(
            kotlin = "dev.wasmo.brevity.Result.Ok<dev.wasmo.brevity.Result<Float, Long>, Double>(dev.wasmo.brevity.Result.Ok<Float, Long>(1.5f))",
            rust = "std::result::Result::Ok(std::result::Result::Ok(1.5))"
          ),
          SampleValue(
            kotlin = "dev.wasmo.brevity.Result.Ok<dev.wasmo.brevity.Result<Float, Long>, Double>(dev.wasmo.brevity.Result.Ok<Float, Long>(kotlin.Float.MAX_VALUE))",
            rust = "std::result::Result::Ok(std::result::Result::Ok(f32::MAX))"
          ),
          SampleValue(
            kotlin = "dev.wasmo.brevity.Result.Ok<dev.wasmo.brevity.Result<Float, Long>, Double>(dev.wasmo.brevity.Result.Error<Float, Long>(kotlin.Long.MAX_VALUE))",
            rust = "std::result::Result::Ok(std::result::Result::Err(i64::MAX))"
          ),
          SampleValue(
            kotlin = "dev.wasmo.brevity.Result.Error<dev.wasmo.brevity.Result<Float, Long>, Double>(-2.5)",
            rust = "std::result::Result::Err(-2.5)"
          ),
          SampleValue(
            kotlin = "dev.wasmo.brevity.Result.Error<dev.wasmo.brevity.Result<Float, Long>, Double>(kotlin.Double.MAX_VALUE)",
            rust = "std::result::Result::Err(f64::MAX)"
          ),
        ),
      ),
      SampleType(
        id = Identifier("result-nested-level"),
        witType = "result<result<s64, s64>, result<s64, s64>>",
        kotlinType = "dev.wasmo.brevity.Result<dev.wasmo.brevity.Result<Long, Long>, dev.wasmo.brevity.Result<Long, Long>>",
        rustType = "Result<Result<i64, i64>, Result<i64, i64>>",
        values = listOf(
          SampleValue(
            kotlin = "dev.wasmo.brevity.Result.Ok<dev.wasmo.brevity.Result<Long, Long>, dev.wasmo.brevity.Result<Long, Long>>(dev.wasmo.brevity.Result.Ok<Long, Long>(100L))",
            rust = "std::result::Result::Ok(std::result::Result::Ok(100))"
          ),
          SampleValue(
            kotlin = "dev.wasmo.brevity.Result.Ok<dev.wasmo.brevity.Result<Long, Long>, dev.wasmo.brevity.Result<Long, Long>>(dev.wasmo.brevity.Result.Error<Long, Long>(100L))",
            rust = "std::result::Result::Ok(std::result::Result::Err(100))"
          ),
          SampleValue(
            kotlin = "dev.wasmo.brevity.Result.Error<dev.wasmo.brevity.Result<Long, Long>, dev.wasmo.brevity.Result<Long, Long>>(dev.wasmo.brevity.Result.Ok<Long, Long>(100L))",
            rust = "std::result::Result::Err(std::result::Result::Ok(100))"
          ),
          SampleValue(
            kotlin = "dev.wasmo.brevity.Result.Error<dev.wasmo.brevity.Result<Long, Long>, dev.wasmo.brevity.Result<Long, Long>>(dev.wasmo.brevity.Result.Error<Long, Long>(100L))",
            rust = "std::result::Result::Err(std::result::Result::Err(100))"
          ),
        ),
      ),
    ),
  )

  @Test
  fun variants() = BrevityExecutionTester(
    workspace = workspace,
    name = "variants",
    rawWitTypeDeclarations = """
      |variant filter { all, none, some(list<string>) }
      |variant number { small(s32), big(s64), narrow(f32), wide(f64) }
      |variant measurement { count(u32), ratio(f32) }
      |record size { width: u32, height: u32 }
      |variant event { quit, key(char), move(tuple<s32, s32>), text(string), resize(size) }
      |
      """.trimMargin(),
    rawWitUseStatements = """
      |use types.{filter, number, measurement, size, event};
      |
      """.trimMargin(),
    types = listOf(
      SampleType(
        id = Identifier("variant-with-and-without-payloads"),
        witType = "filter",
        kotlinType = "wit.brevity.testing.Filter",
        rustType = "bindings::Filter",
        values = listOf(
          SampleValue(kotlin = "wit.brevity.testing.Filter.All", rust = "bindings::Filter::All"),
          SampleValue(kotlin = "wit.brevity.testing.Filter.None", rust = "bindings::Filter::None"),
          SampleValue(kotlin = "wit.brevity.testing.Filter.Some(listOf())", rust = "bindings::Filter::Some(vec![])"),
          SampleValue(
            kotlin = "wit.brevity.testing.Filter.Some(listOf(\"glazed\", \"jelly\"))",
            rust = "bindings::Filter::Some(vec![\"glazed\".to_string(), \"jelly\".to_string()])"
          ),
        ),
        borrowRustValue = { "&($it)" }
      ),
      SampleType(
        id = Identifier("variant-merged-core-payloads"),
        witType = "number",
        kotlinType = "wit.brevity.testing.Number",
        rustType = "bindings::Number",
        values = listOf(
          SampleValue(kotlin = "wit.brevity.testing.Number.Small(-1)", rust = "bindings::Number::Small(-1)"),
          SampleValue(kotlin = "wit.brevity.testing.Number.Small(kotlin.Int.MAX_VALUE)", rust = "bindings::Number::Small(i32::MAX)"),
          SampleValue(kotlin = "wit.brevity.testing.Number.Big(kotlin.Long.MIN_VALUE)", rust = "bindings::Number::Big(i64::MIN)"),
          SampleValue(kotlin = "wit.brevity.testing.Number.Narrow(1.5f)", rust = "bindings::Number::Narrow(1.5)"),
          SampleValue(kotlin = "wit.brevity.testing.Number.Wide(-2.5)", rust = "bindings::Number::Wide(-2.5)"),
          SampleValue(kotlin = "wit.brevity.testing.Number.Wide(kotlin.Double.MAX_VALUE)", rust = "bindings::Number::Wide(f64::MAX)"),
        ),
      ),
      SampleType(
        id = Identifier("variant-sharing-32bit-payload"),
        witType = "measurement",
        kotlinType = "wit.brevity.testing.Measurement",
        rustType = "bindings::Measurement",
        values = listOf(
          SampleValue(kotlin = "wit.brevity.testing.Measurement.Count(0U)", rust = "bindings::Measurement::Count(0)"),
          SampleValue(kotlin = "wit.brevity.testing.Measurement.Count(kotlin.UInt.MAX_VALUE)", rust = "bindings::Measurement::Count(u32::MAX)"),
          SampleValue(kotlin = "wit.brevity.testing.Measurement.Ratio(0.5f)", rust = "bindings::Measurement::Ratio(0.5)"),
          SampleValue(kotlin = "wit.brevity.testing.Measurement.Ratio(kotlin.Float.MAX_VALUE)", rust = "bindings::Measurement::Ratio(f32::MAX)"),
        ),
      ),
      SampleType(
        id = Identifier("variant-mixed-payloads"),
        witType = "event",
        kotlinType = "wit.brevity.testing.Event",
        rustType = "bindings::Event",
        values = listOf(
          SampleValue(kotlin = "wit.brevity.testing.Event.Quit", rust = "bindings::Event::Quit"),
          SampleValue(kotlin = "wit.brevity.testing.Event.Key('a'.code)", rust = "bindings::Event::Key('a')"),
          SampleValue(kotlin = "wit.brevity.testing.Event.Move(1 to 2)", rust = "bindings::Event::Move((1, 2))"),
          SampleValue(
            kotlin = "wit.brevity.testing.Event.Text(\"\uD83C\uDF69s are amazing!\")",
            rust = "bindings::Event::Text(\"\uD83C\uDF69s are amazing!\".to_string())"
          ),
          SampleValue(
            kotlin = "wit.brevity.testing.Event.Resize(wit.brevity.testing.Size(width = 10U, height = 15U))",
            rust = "bindings::Event::Resize(bindings::Size{ width: 10, height: 15 })"
          ),
        ),
        borrowRustValue = { "&($it)" }
      ),
    ),
  )

  @Test
  fun records() = BrevityExecutionTester(
    workspace = workspace,
    name = "records",
    rawWitTypeDeclarations = """
      |record loyalty-card { stamps: u32 }
      |record label { text: string }
      |record nutrition { vegan: bool, calories: u16, sugar-grams: f32, sodium-mg: u64, fat-grams: f64, grade: char }
      |record box { label: string, flavours: list<string>, barcode: list<u8> }
      |enum glaze { plain, maple, chocolate }
      |flags toppings { sprinkles, nuts, coconut }
      |variant filling { none, jam(string), custard(u8) }
      |record special-order { glaze: glaze, toppings: toppings, filling: filling, discount: option<u8>, note: option<string>, stock: result<u16, string>, shelf: tuple<u8, u8> }
      |record line-item { name: string, quantity: u8 }
      |record receipt { id: u64, first: line-item, rest: list<line-item>, gift: option<line-item> }
      |record keywords { unit-price: u32, %type: u8, in: u8, object: u8 }
      |
      """.trimMargin(),
    rawWitUseStatements = """
      |use types.{loyalty-card, label, nutrition, box, glaze, toppings, filling, special-order, line-item, receipt, keywords};
      |
      """.trimMargin(),
    types = listOf(
      SampleType(
        id = Identifier("single-scalar-record"),
        witType = "loyalty-card",
        kotlinType = "wit.brevity.testing.LoyaltyCard",
        rustType = "bindings::LoyaltyCard",
        values = listOf(
          SampleValue(kotlin = "wit.brevity.testing.LoyaltyCard(stamps = 0U)", rust = "(bindings::LoyaltyCard { stamps: 0 })"),
          SampleValue(kotlin = "wit.brevity.testing.LoyaltyCard(stamps = 9U)", rust = "(bindings::LoyaltyCard { stamps: 9 })"),
          SampleValue(kotlin = "wit.brevity.testing.LoyaltyCard(stamps = kotlin.UInt.MAX_VALUE)", rust = "(bindings::LoyaltyCard { stamps: u32::MAX })"),
        ),
      ),
      SampleType(
        id = Identifier("single-string-record"),
        witType = "label",
        kotlinType = "wit.brevity.testing.Label",
        rustType = "bindings::Label",
        values = listOf(
          SampleValue(kotlin = "wit.brevity.testing.Label(text = \"\")", rust = "(bindings::Label { text: \"\".to_string() })"),
          SampleValue(kotlin = "wit.brevity.testing.Label(text = \"Maple Dip\")", rust = "(bindings::Label { text: \"Maple Dip\".to_string() })"),
          SampleValue(kotlin = "wit.brevity.testing.Label(text = \"\uD83C\uDF69s\")", rust = "(bindings::Label { text: \"\uD83C\uDF69s\".to_string() })"),
        ),
        borrowRustValue = { "&($it)" }
      ),
      SampleType(
        id = Identifier("mixed-scalars-record"),
        witType = "nutrition",
        kotlinType = "wit.brevity.testing.Nutrition",
        rustType = "bindings::Nutrition",
        values = listOf(
          SampleValue(
            kotlin = "wit.brevity.testing.Nutrition(vegan = false, calories = 0.toUShort(), sugarGrams = 0.0f, sodiumMg = 0UL, fatGrams = 0.0, grade = 'F'.code)",
            rust = "(bindings::Nutrition { vegan: false, calories: 0, sugar_grams: 0.0, sodium_mg: 0, fat_grams: 0.0, grade: 'F' })"
          ),
          SampleValue(
            kotlin = "wit.brevity.testing.Nutrition(vegan = true, calories = 260.toUShort(), sugarGrams = 12.5f, sodiumMg = 330UL, fatGrams = 14.25, grade = 'A'.code)",
            rust = "(bindings::Nutrition { vegan: true, calories: 260, sugar_grams: 12.5, sodium_mg: 330, fat_grams: 14.25, grade: 'A' })"
          ),
          SampleValue(
            kotlin = "wit.brevity.testing.Nutrition(vegan = true, calories = kotlin.UShort.MAX_VALUE, sugarGrams = kotlin.Float.MAX_VALUE, sodiumMg = kotlin.ULong.MAX_VALUE, fatGrams = kotlin.Double.NEGATIVE_INFINITY, grade = 0x1F369)",
            rust = "(bindings::Nutrition { vegan: true, calories: u16::MAX, sugar_grams: f32::MAX, sodium_mg: u64::MAX, fat_grams: f64::NEG_INFINITY, grade: '\\u{1F369}' })"
          ),
        ),
      ),
      SampleType(
        id = Identifier("list-fields-record"),
        witType = "box",
        kotlinType = "wit.brevity.testing.Box",
        rustType = "bindings::Box",
        values = listOf(
          SampleValue(
            kotlin = "wit.brevity.testing.Box(label = \"\", flavours = listOf(), barcode = okio.ByteString.EMPTY)",
            rust = "(bindings::Box { label: \"\".to_string(), flavours: vec![], barcode: vec![] })"
          ),
          SampleValue(
            kotlin = "wit.brevity.testing.Box(label = \"Assorted\", flavours = listOf(\"glazed\", \"jelly\", \"\"), barcode = okio.ByteString.of(0.toByte(), 127.toByte(), 128.toByte(), 255.toByte()))",
            rust = "(bindings::Box { label: \"Assorted\".to_string(), flavours: vec![\"glazed\".to_string(), \"jelly\".to_string(), \"\".to_string()], barcode: vec![0, 127, 128, 255] })"
          ),
          SampleValue(
            kotlin = "wit.brevity.testing.Box(label = \"\uD83C\uDF69\", flavours = listOf(\"\uD83C\uDF53\"), barcode = okio.ByteString.of(7.toByte()))",
            rust = "(bindings::Box { label: \"\uD83C\uDF69\".to_string(), flavours: vec![\"\uD83C\uDF53\".to_string()], barcode: vec![7] })"
          ),
        ),
        borrowRustValue = { "&($it)" }
      ),
      SampleType(
        id = Identifier("compound-fields-record"),
        witType = "special-order",
        kotlinType = "wit.brevity.testing.SpecialOrder",
        rustType = "bindings::SpecialOrder",
        values = listOf(
          SampleValue(
            kotlin = "wit.brevity.testing.SpecialOrder(" +
              "glaze = wit.brevity.testing.Glaze.Plain, " +
              "toppings = wit.brevity.testing.Toppings(sprinkles = false, nuts = false, coconut = false), " +
              "filling = wit.brevity.testing.Filling.None, " +
              "discount = null, note = null, " +
              "stock = dev.wasmo.brevity.Result.Error<UShort, String>(\"sold out\"), " +
              "shelf = Pair(0.toUByte(), 0.toUByte()))",
            rust = "(bindings::SpecialOrder { " +
              "glaze: bindings::Glaze::Plain, " +
              "toppings: bindings::Toppings::empty(), " +
              "filling: bindings::Filling::None, " +
              "discount: None, note: None, " +
              "stock: Err(\"sold out\".to_string()), " +
              "shelf: (0, 0) })"
          ),
          SampleValue(
            kotlin = "wit.brevity.testing.SpecialOrder(" +
              "glaze = wit.brevity.testing.Glaze.Maple, " +
              "toppings = wit.brevity.testing.Toppings(sprinkles = true, nuts = false, coconut = true), " +
              "filling = wit.brevity.testing.Filling.Jam(\"raspberry\"), " +
              "discount = 10.toUByte(), note = \"\", " +
              "stock = dev.wasmo.brevity.Result.Ok<UShort, String>(12.toUShort()), " +
              "shelf = Pair(1.toUByte(), 2.toUByte()))",
            rust = "(bindings::SpecialOrder { " +
              "glaze: bindings::Glaze::Maple, " +
              "toppings: bindings::Toppings::SPRINKLES | bindings::Toppings::COCONUT, " +
              "filling: bindings::Filling::Jam(\"raspberry\".to_string()), " +
              "discount: Some(10), note: Some(\"\".to_string()), " +
              "stock: Ok(12), " +
              "shelf: (1, 2) })"
          ),
          SampleValue(
            kotlin = "wit.brevity.testing.SpecialOrder(" +
              "glaze = wit.brevity.testing.Glaze.Chocolate, " +
              "toppings = wit.brevity.testing.Toppings(sprinkles = true, nuts = true, coconut = true), " +
              "filling = wit.brevity.testing.Filling.Custard(kotlin.UByte.MAX_VALUE), " +
              "discount = kotlin.UByte.MAX_VALUE, note = \"extra \uD83C\uDF69\", " +
              "stock = dev.wasmo.brevity.Result.Ok<UShort, String>(kotlin.UShort.MAX_VALUE), " +
              "shelf = Pair(kotlin.UByte.MAX_VALUE, kotlin.UByte.MAX_VALUE))",
            rust = "(bindings::SpecialOrder { " +
              "glaze: bindings::Glaze::Chocolate, " +
              "toppings: bindings::Toppings::NUTS | bindings::Toppings::SPRINKLES | bindings::Toppings::COCONUT, " +
              "filling: bindings::Filling::Custard(u8::MAX), " +
              "discount: Some(u8::MAX), note: Some(\"extra \uD83C\uDF69\".to_string()), " +
              "stock: Ok(u16::MAX), " +
              "shelf: (u8::MAX, u8::MAX) })"
          ),
        ),
        borrowRustValue = { "&($it)" }
      ),
      SampleType(
        id = Identifier("nested-record-record"),
        witType = "receipt",
        kotlinType = "wit.brevity.testing.Receipt",
        rustType = "bindings::Receipt",
        values = listOf(
          SampleValue(
            kotlin = "wit.brevity.testing.Receipt(id = 0UL, " +
              "first = wit.brevity.testing.LineItem(name = \"\", quantity = 0.toUByte()), " +
              "rest = listOf(), " +
              "gift = null)",
            rust = "(bindings::Receipt { id: 0, " +
              "first: bindings::LineItem { name: \"\".to_string(), quantity: 0 }, " +
              "rest: vec![], " +
              "gift: None })"
          ),
          SampleValue(
            kotlin = "wit.brevity.testing.Receipt(id = 42UL, " +
              "first = wit.brevity.testing.LineItem(name = \"Maple Dip\", quantity = 6.toUByte()), " +
              "rest = listOf(wit.brevity.testing.LineItem(name = \"Pink Sprinkle\", quantity = 12.toUByte()), wit.brevity.testing.LineItem(name = \"Coffee\", quantity = 1.toUByte())), " +
              "gift = wit.brevity.testing.LineItem(name = \"Donut Hole\", quantity = 1.toUByte()))",
            rust = "(bindings::Receipt { id: 42, " +
              "first: bindings::LineItem { name: \"Maple Dip\".to_string(), quantity: 6 }, " +
              "rest: vec![bindings::LineItem { name: \"Pink Sprinkle\".to_string(), quantity: 12 }, bindings::LineItem { name: \"Coffee\".to_string(), quantity: 1 }], " +
              "gift: Some(bindings::LineItem { name: \"Donut Hole\".to_string(), quantity: 1 }) })"
          ),
          SampleValue(
            kotlin = "wit.brevity.testing.Receipt(id = kotlin.ULong.MAX_VALUE, " +
              "first = wit.brevity.testing.LineItem(name = \"\uD83C\uDF69\", quantity = kotlin.UByte.MAX_VALUE), " +
              "rest = listOf(wit.brevity.testing.LineItem(name = \"\", quantity = 0.toUByte())), " +
              "gift = null)",
            rust = "(bindings::Receipt { id: u64::MAX, " +
              "first: bindings::LineItem { name: \"\uD83C\uDF69\".to_string(), quantity: u8::MAX }, " +
              "rest: vec![bindings::LineItem { name: \"\".to_string(), quantity: 0 }], " +
              "gift: None })"
          ),
        ),
        borrowRustValue = { "&($it)" }
      ),
      SampleType(
        id = Identifier("escaped-field-names-record"),
        witType = "keywords",
        kotlinType = "wit.brevity.testing.Keywords",
        rustType = "bindings::Keywords",
        values = listOf(
          SampleValue(
            kotlin = "wit.brevity.testing.Keywords(unitPrice = 0U, type = 0.toUByte(), `in` = 0.toUByte(), `object` = 0.toUByte())",
            rust = "(bindings::Keywords { unit_price: 0, type_: 0, in_: 0, object: 0 })"
          ),
          SampleValue(
            kotlin = "wit.brevity.testing.Keywords(unitPrice = 1U, type = 2.toUByte(), `in` = 3.toUByte(), `object` = 4.toUByte())",
            rust = "(bindings::Keywords { unit_price: 1, type_: 2, in_: 3, object: 4 })"
          ),
          SampleValue(
            kotlin = "wit.brevity.testing.Keywords(unitPrice = kotlin.UInt.MAX_VALUE, type = kotlin.UByte.MAX_VALUE, `in` = kotlin.UByte.MAX_VALUE, `object` = kotlin.UByte.MAX_VALUE)",
            rust = "(bindings::Keywords {  unit_price: u32::MAX, type_: u8::MAX, in_: u8::MAX, object: u8::MAX })"
          ),
        ),
      ),
    ),
  )

  @Test
  fun wideRecords(): BrevityExecutionTester {
    val recordSizes = listOf(
      15, // Last flat size for Async.
      16, // Last flat size for Sync.
      17, // Both not flattened.
    )
    return BrevityExecutionTester(
      workspace = workspace,
      name = "wideRecords",
      rawWitTypeDeclarations = recordSizes.joinToString(separator = "\n") { size ->
        """
        |record wide-record-${size} {
        |  ${List(size) { "f${it + 1}: u32" }.joinToString(separator = ",")}
        |}
        |
        """.trimMargin()
      },
      rawWitUseStatements = """
        |use types.{${recordSizes.joinToString { "wide-record-$it" }}};
        |
        """.trimMargin(),
      types = recordSizes.map { i ->
        SampleType(
          id = Identifier("wide-record-$i"),
          witType = "wide-record-$i",
          kotlinType = "wit.brevity.testing.WideRecord${i}",
          rustType = "bindings::WideRecord${i}",
          values = buildList {
            // Zeroed out
            add(
              SampleValue(
                kotlin = "wit.brevity.testing.WideRecord${i}(${
                  List(i) { param -> "f${param + 1} = 0U" }.joinToString(separator = ",")
                })",
                rust = "(bindings::WideRecord${i} { ${
                  List(i) { param -> "f${param + 1}: 0" }.joinToString(separator = ",")
                }})",
              ),
            )
            // Incrementing
            add(
              SampleValue(
                kotlin = "wit.brevity.testing.WideRecord${i}(${
                  List(i) { param -> "f${param + 1} = ${param}U" }.joinToString(separator = ",")
                })",
                rust = "(bindings::WideRecord${i} { ${
                  List(i) { param -> "f${param + 1}: $param" }.joinToString(separator = ",")
                }})",
              ),
            )
            // All MAX_VALUE
            add(
              SampleValue(
                kotlin = "wit.brevity.testing.WideRecord${i}(${
                  List(i) { param -> "f${param + 1} = kotlin.UInt.MAX_VALUE" }.joinToString(separator = ",")
                })",
                rust = "(bindings::WideRecord${i} { ${
                  List(i) { param -> "f${param + 1}: u32::MAX" }.joinToString(separator = ",")
                }})",
              ),
            )
          },
        )
      },
    )
  }
}
