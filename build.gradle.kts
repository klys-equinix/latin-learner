buildscript {
    repositories {
        maven("https://nexus.equinix.com/repository/public/")
    }
    dependencies {
        classpath("com.android.tools.build:gradle:8.9.3")
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.1.21")
        classpath("org.jetbrains.kotlin:compose-compiler-gradle-plugin:2.1.21")
        classpath("com.google.devtools.ksp:symbol-processing-gradle-plugin:2.1.21-2.0.1")
        // Nexus firewall quarantines netty 4.1.93 (AGP transitive); force newer.
        classpath(platform("io.netty:netty-bom:4.1.124.Final"))
    }
}
