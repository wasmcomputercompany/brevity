# Brevity CI
#
# This file includes code from Gradle's Dockerfile
# Copyright 2025 Gradle Inc.
# https://www.apache.org/licenses/LICENSE-2.0
# See https://github.com/gradle/docker-gradle/blob/master/jdk21-alpine/Dockerfile
#
# This file includes code from Rust's Dockerfile
# Copyright (c) The Rust Project Contributors.
# https://github.com/rust-lang/docker-rust/blob/master/LICENSE-APACHE
# See https://github.com/rust-lang/docker-rust/blob/master/stable/alpine3.23/Dockerfile

FROM eclipse-temurin:25-alpine-3.23

RUN set -o errexit -o nounset \
    && echo "Installing utilities with apk" \
    && apk add --no-cache \
      make \
      curl \
      tar \
      xz \
      \
    && echo "Testing utilities" \
    && which awk \
    && which curl \
    && which cut \
    && which grep \
    && which gunzip \
    && which sha256sum \
    && which sed \
    && which tar \
    && which tr \
    && which unzip

# Rust.
# https://releases.rs/
RUN apk add --no-cache \
    ca-certificates \
    musl-dev \
    gcc
ENV RUSTUP_HOME="/usr/local/rustup"
ENV CARGO_HOME="/usr/local/cargo"
ENV PATH="/usr/local/cargo/bin:$PATH"
ENV RUST_VERSION="1.100.1"
ENV BINSTALL_DISABLE_TELEMETRY="true"
RUN --mount=type=cache,target=/downloads,rw \
    set -eux; \
    arch="$(apk --print-arch)"; \
    case "$arch" in \
        'x86_64') \
            rustArch='x86_64-unknown-linux-musl'; \
            rustupSha256='9cd3fda5fd293890e36ab271af6a786ee22084b5f6c2b83fd8323cec6f0992c1'; \
            ;; \
        'aarch64') \
            rustArch='aarch64-unknown-linux-musl'; \
            rustupSha256='88761caacddb92cd79b0b1f939f3990ba1997d701a38b3e8dd6746a562f2a759'; \
            ;; \
        'ppc64le') \
            rustArch='powerpc64le-unknown-linux-musl'; \
            rustupSha256='e15d033af90b7a55d170aac2d82cc28ddd96dbfcdda7c6d4eb8cb064a99c4646'; \
            ;; \
        *) \
            echo >&2 "unsupported architecture: $arch"; \
            exit 1; \
            ;; \
    esac; \
    \
    url="https://static.rust-lang.org/rustup/archive/1.29.0/${rustArch}/rustup-init"; \
    wget "$url"; \
    echo "${rustupSha256} *rustup-init" | sha256sum -c -; \
    \
    chmod +x rustup-init; \
    ./rustup-init -y --no-modify-path --profile minimal --default-toolchain $RUST_VERSION --default-host ${rustArch}; \
    rm rustup-init; \
    chmod -R a+w $RUSTUP_HOME $CARGO_HOME; \
    \
    rustup --version; \
    cargo --version; \
    rustc --version

RUN echo "Adding Rust WebAssembly tools" \
    && rustup target add wasm32-wasip3 \
    && cargo install wkg

RUN echo "Seeding the Rust cache" \
    && cd /root/ \
    && cargo new sample_project \
    && cd /root/sample_project \
    && cargo add wit-bindgen \
    && cargo build --target=wasm32-wasip3 --release \
    && rm -rf /root/sample_project

# wasmtime
# https://github.com/bytecodealliance/wasmtime/releases
ENV WASMTIME_VERSION="51.0.1"
RUN --mount=type=cache,target=/downloads,rw \
    set -eux; \
    arch="$(apk --print-arch)"; \
    echo "Adding wasmtime" \
    && if [ ! -e "/downloads/wasmtime-${arch}-${WASMTIME_VERSION}.tar.xz" ]; then \
          echo "Downloading wasmtime ${arch} ${WASMTIME_VERSION}" ; \
          curl --fail --silent --show-error --location --output "/downloads/wasmtime-${arch}-${WASMTIME_VERSION}.tar.xz" "https://github.com/bytecodealliance/wasmtime/releases/download/v${WASMTIME_VERSION}/wasmtime-v${WASMTIME_VERSION}-${arch}-musl.tar.xz" ; \
       fi \
    && tar xvf "/downloads/wasmtime-${arch}-${WASMTIME_VERSION}.tar.xz" \
    && mv "wasmtime-v${WASMTIME_VERSION}-${arch}-musl/wasmtime" "/usr/local/cargo/bin/wasmtime" \
    && rm -rf "wasmtime-v${WASMTIME_VERSION}-${arch}-musl" \
    && chmod +x /usr/local/cargo/bin/wasmtime

# wasm-tools
# https://github.com/bytecodealliance/wasm-tools/releases
ENV WASM_TOOLS_VERSION="1.264.0"
RUN --mount=type=cache,target=/downloads,rw \
    set -eux; \
    arch="$(apk --print-arch)"; \
    echo "Adding wasm-tools" \
    && if [ ! -e "/downloads/wasm-tools-${arch}-${WASM_TOOLS_VERSION}.tar.gz" ]; then \
          echo "Downloading wasm-tools ${arch} ${WASM_TOOLS_VERSION}" ; \
          curl --fail --silent --show-error --location --output "/downloads/wasm-tools-${arch}-${WASM_TOOLS_VERSION}.tar.gz" "https://github.com/bytecodealliance/wasm-tools/releases/download/v${WASM_TOOLS_VERSION}/wasm-tools-${WASM_TOOLS_VERSION}-${arch}-musl.tar.gz" ; \
       fi \
    && tar xvf "/downloads/wasm-tools-${arch}-${WASM_TOOLS_VERSION}.tar.gz" \
    && mv "wasm-tools-${WASM_TOOLS_VERSION}-${arch}-musl/wasm-tools" "/usr/local/cargo/bin/wasm-tools" \
    && rm -rf "wasm-tools-${WASM_TOOLS_VERSION}-${arch}-musl" \
    && chmod +x /usr/local/cargo/bin/wasm-tools

# Gradle.
# https://gradle.org/releases/
ENV GRADLE_VERSION="9.9.3"
ARG GRADLE_DOWNLOAD_SHA256="4f2135b741f272acc88c168a52202a0a63fceee0cd61ee753da79694cd2b1e4b"
ENV GRADLE_HOME="/opt/gradle"
VOLUME "/home/gradle/.gradle"
WORKDIR "/home/gradle"
RUN --mount=type=cache,target=/downloads,rw \
    set -o errexit -o nounset \
    \
    && echo "Adding gradle user and group" \
    && addgroup --system --gid 1000 gradle \
    && adduser --system --ingroup gradle --uid 1000 --shell /bin/ash gradle \
    && mkdir /home/gradle/.gradle \
    && chown -R gradle:gradle /home/gradle \
    && chmod -R o+rwx /home/gradle \
    \
    && echo "Symlinking root Gradle cache to gradle Gradle cache" \
    && ln -s /home/gradle/.gradle /root/.gradle \
    \
    && if [ ! -e "/downloads/gradle-$GRADLE_VERSION-bin.zip" ]; then \
          echo "Downloading Gradle $GRADLE_VERSION" ; \
          curl --fail --silent --show-error --location --output "/downloads/gradle-$GRADLE_VERSION-bin.zip" "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip" ; \
       fi \
    && echo "Checking Gradle download hash" \
    && echo "$GRADLE_DOWNLOAD_SHA256 /downloads/gradle-$GRADLE_VERSION-bin.zip" | sha256sum -c - \
    \
    && echo "Installing Gradle" \
    && unzip "/downloads/gradle-$GRADLE_VERSION-bin.zip" \
    && mv "gradle-$GRADLE_VERSION" "$GRADLE_HOME/" \
    && ln -s "$GRADLE_HOME/bin/gradle" /usr/bin/gradle
USER gradle
RUN set -o errexit -o nounset \
    && echo "Testing Gradle installation" \
    && gradle --stacktrace --debug --version
USER root

# Kotlin toolchain.
# We run '--version' because it downloads its dependencies on the first run.
ENV KOTLIN_CLI_VERSION="0.15.0"
ENV KOTLIN_CLI_HOME="/root/.local/bin"
ENV KOTLIN_CLI_JAVA_HOME="$JAVA_HOME"
ENV KOTLIN_CLI_NO_WELCOME_BANNER="1"
ENV PATH="$KOTLIN_CLI_HOME:$PATH"
RUN echo "Installing Kotlin toolchain" \
    && set -o errexit -o nounset \
    && curl -fsSL https://kotl.in/install.sh | sh \
    && cd "$KOTLIN_CLI_HOME" \
    && kotlin update --target-version "$KOTLIN_CLI_VERSION" --create \
    && kotlin --version \
    && cd /

CMD ["gradle"]
