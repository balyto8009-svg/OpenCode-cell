pluginManagement {
    // Espejo local opcional: sirve para los artefactos grandes que esta red no
    // logra descargar de forma estable. Si la carpeta no existe, se ignora.
    val localMavenMirror = java.io.File("C:/Users/Baly/.gradle/local-maven")
    repositories {
        if (localMavenMirror.exists()) {
            maven { url = localMavenMirror.toURI() }
        }
        // En esta red dl.google.com/Maven responde 404. Gradle aborta la
        // resolución si un repo devuelve 5xx, por eso Maven Central va primero
        // (responde 404 cuando falta algo y Gradle pasa al siguiente repo) y
        // Aliyun queda como espejo para los artefactos propios de Google.
        maven("https://repo.maven.apache.org/maven2")
        maven("https://maven.aliyun.com/repository/google")
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    val localMavenMirror = java.io.File("C:/Users/Baly/.gradle/local-maven")
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        if (localMavenMirror.exists()) {
            maven { url = localMavenMirror.toURI() }
        }
        maven("https://repo.maven.apache.org/maven2")
        maven("https://maven.aliyun.com/repository/google")
        google()
        mavenCentral()
    }
}

rootProject.name = "AgenciaEnvios"
include(":app")
