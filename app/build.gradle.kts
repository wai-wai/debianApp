plugins {
    id("com.android.application")
}

android {
    namespace = "com.agentos.vmprobe"
    compileSdk = 35
    ndkVersion = "27.2.12479018"

    defaultConfig {
        applicationId = "com.agentos.vmprobe"
        minSdk = 26
        // 刻意固定 28：Android 10+ 对 targetSdk>=29 的应用禁止执行私有目录文件（W^X），
        // 这正是本探针要验证的核心约束之一。
        targetSdk = 28
        versionCode = 462
        versionName = "3.5.171"

        ndk {
            abiFilters += "arm64-v8a"
        }
        externalNativeBuild {
            cmake {
                arguments += "-DANDROID_STL=none"
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildTypes {
        getByName("debug") {
            isMinifyEnabled = false
        }
    }

    /* 3.4.56：rootfs 镜像（141 MB）打进 assets——gzip 已是压缩格式，
       aapt 再压一遍白白拖慢打包几十秒，关掉按原样存储。
       注意别叫 *.tar.gz：AGP 8.7 的 mergeAssets 会把 .tar.gz 解压改名（实测），
       所以镜像文件名用 .tgz。 */
    androidResources {
        noCompress += "gz"
        noCompress += "tgz"
    }
}

dependencies {
    /* 3.4.60-b：后台密码随机化用 bcrypt（maccms 存 $2y$，password_verify 认 $2a/$2b/$2y） */
    implementation("org.mindrot:jbcrypt:0.4")
    /* 3.4.75：代理订阅扫码导入——ZXing core 纯 Java（无 AndroidX 依赖，约 600 KB）识别二维码 */
    implementation(files("libs/zxing-core-3.5.3.jar"))
}














