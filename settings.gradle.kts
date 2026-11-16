pluginManagement {
    repositories {
        maven("https://nexus.equinix.com/repository/public/")
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven("https://nexus.equinix.com/repository/public/")
    }
}
rootProject.name = "latin-learner"
include(":app")
