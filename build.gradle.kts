plugins {
    id("org.jlleitschuh.gradle.ktlint") version "15.0.1"
}

buildscript {
    val targetSdkVersion = 37

    repositories {
        mavenCentral()
        google()
    }

    dependencies {
        classpath("com.android.tools.build:gradle:9.5.3")
        // https://kotlinlang.org/docs/releases.html#release-details
        // https://mvnrepository.com/artifact/org.jetbrains.kotlin/kotlin-gradle-plugin
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.5.0")
    }

    // https://github.com/facebook/flipper/issues/146#issuecomment-463667556
    configurations.configureEach {
        resolutionStrategy.eachDependency {
            if (requested.group == "androidx" && !requested.name.startsWith("multidex")) {
                useVersion("$targetSdkVersion.+")
            }
        }
    }
}

extra["compileSdkVersion"] = 37
extra["buildToolsVersion"] = "37.0.0"
extra["minSdkVersion"] = 31
extra["targetSdkVersion"] = 37

// Lookup the latest here: https://mvnrepository.com/
extra["annotationVersion"] = "1.0.1"
extra["appCompatVersion"] =
    "1.8.0" // https://mvnrepository.com/artifact/androidx.appcompat/appcompat
extra["espressoCoreVersion"] =
    "3.7.0" // https://mvnrepository.com/artifact/androidx.test.espresso/espresso-core
extra["jodaTimeVersion"] = "2.15.1" // https://github.com/JodaOrg/joda-time/releases
extra["junitVersion"] = "4.13.2"
extra["junitJupiterVersion"] = "6.1.3"
extra["kotestVersion"] = "6.2.6"
extra["preferenceVersion"] = "1.2.1"
extra["testCoreVersion"] = "1.7.0"
extra["testRulesVersion"] = "1.7.0"
extra["testRunnerVersion"] = "1.7.0"
extra["ktxVersion"] = "1.19.1" // https://androidx.tech/artifacts/core/core-ktx/

allprojects {
    repositories {
        mavenCentral()
        google()
    }
}
