pluginManagement {
    repositories {
        maven { url = uri("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/") }
        google()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven {
            url = uri("https://jitpack.io")
            content { includeGroup("com.github.h1s97x") }
        }
        mavenLocal()
        maven {
            url = uri("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/")
            content { excludeGroup("com.github.h1s97x") }
        }
        google()
        maven { url = uri("https://plugins.gradle.org/m2/") }
    }
}

rootProject.name = "ZenKit Scanner"
include(":app")

val zenkitCommonPath = providers.gradleProperty("zenkitCommonPath")
if (zenkitCommonPath.isPresent) {
    includeBuild(zenkitCommonPath.get()) {
        dependencySubstitution {
            substitute(module("com.github.h1s97x:common")).using(project(":common"))
        }
    }
}
