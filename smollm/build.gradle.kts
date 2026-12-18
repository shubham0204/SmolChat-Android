/*
 * Copyright (C) 2024 Shubham Panchal
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "io.shubham0204.smollm"
    compileSdk {
        version =
            release(37) {
                minorApiLevel = 2
            }
    }
    ndkVersion = "27.2.12479018"

    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
        externalNativeBuild {
            cmake {
                cppFlags += listOf()
                // allow compiling 16 KB page-aligned shared libraries
                // https://developer.android.com/guide/practices/page-sizes#compile-r27
                arguments += listOf("-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON")
                arguments += "-DCMAKE_BUILD_TYPE=Release"
                arguments += "-DCMAKE_MESSAGE_LOG_LEVEL=DEBUG"
                arguments += "-DCMAKE_VERBOSE_MAKEFILE=ON"

                arguments += "-DBUILD_SHARED_LIBS=ON"
                // libllama.so and libllama-common.so are separate shared libraries that both
                // use the C++ STL, so they must share a single libc++ runtime. With the default
                // c++_static, each .so gets its own copy of libc++ globals (e.g. std::locale),
                // and objects created in one library but destroyed in the other crash.
                // https://developer.android.com/ndk/guides/cpp-support#one_stl_per_app
                arguments += "-DANDROID_STL=c++_shared"
                arguments += "-DLLAMA_BUILD_COMMON=ON"
                arguments += "-DLLAMA_CURL=OFF"
                arguments += "-DGGML_LLAMAFILE=OFF"
                // (debugging) uncomment the following line to enable debug builds
                // and attach hardware-assisted address sanitizer
                // arguments += "-DCMAKE_BUILD_TYPE=Debug"
                // arguments += listOf("-DANDROID_SANITIZE=hwaddress")

                // Vulkan compilation setup
                // Set VULKAN_SDK env var to point to the downloaded LunarG Vulkan SDK
                val vulkanSdk = System.getenv("VULKAN_SDK")
                if (!vulkanSdk.isNullOrBlank()) {
                    println("llama.cpp will be compiled with Vulkan SDK.")
                    cppFlags += "-isystem$vulkanSdk/include"
                    arguments += "-DANDROID_PLATFORM=android-28"
                    arguments += "-DGGML_VULKAN=ON"
                    val spirvHeadersDir =
                        listOf(
                                "$vulkanSdk/lib/cmake/SPIRV-Headers",
                                "$vulkanSdk/share/cmake/SPIRV-Headers",
                            )
                            .firstOrNull { file(it).exists() }
                            ?: "$vulkanSdk/lib/cmake/SPIRV-Headers"
                    arguments += "-DCMAKE_PREFIX_PATH=$vulkanSdk"
                    arguments += "-DSPIRV-Headers_DIR=$spirvHeadersDir"
                    arguments += "-DVulkan_GLSLC_EXECUTABLE=$vulkanSdk/bin/glslc"
                } else {
                    println("Skipping compilation for Vulkan as VULKAN_SDK was not set.")
                }
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.1")
    testImplementation(libs.junit)
    androidTestImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation(libs.androidx.junit)
}
