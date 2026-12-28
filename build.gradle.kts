buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        classpath("com.android.tools.build:gradle:9.5.3")
        // AGP 9.5 built-in Kotlin: KGP 2.2.10 is AGP's default/minimum; the
        // compose compiler plugin aligns KGP to its own version.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.2.10")
        classpath("org.jetbrains.kotlin:compose-compiler-gradle-plugin:2.2.10")
        // KSP 2.3.0+ supports AGP built-in Kotlin and is no longer tied to a
        // Kotlin version.
        classpath("com.google.devtools.ksp:symbol-processing-gradle-plugin:2.3.16")
        // Nexus firewall quarantines netty 4.1.93 (AGP transitive); force newer.
        classpath(platform("io.netty:netty-bom:4.1.124.Final"))
    }
}
