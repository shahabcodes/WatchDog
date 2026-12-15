// A stand-alone test app for the e2e suite (not part of the product build):
// one activity that goes into picture-in-picture on demand.
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "floater"
