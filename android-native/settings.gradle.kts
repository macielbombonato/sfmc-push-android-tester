pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // Repositório oficial do MobilePush SDK (Marketing Cloud Engagement)
        maven("https://salesforce-marketingcloud.github.io/MarketingCloudSDK-Android/repository")
    }
}

rootProject.name = "mc-push-android-tester"
include(":app")
