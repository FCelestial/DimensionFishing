plugins {
    `java-library`
    id("com.gradleup.shadow") version "9.4.1"
}

repositories {
    mavenCentral()
    gradlePluginPortal()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    // Paper API
    compileOnly("io.papermc.paper:paper-api:1.21.8-R0.1-SNAPSHOT")
    // EMF v2.4.3 shadow jar（含 api 模块）
    // 通过本地 file 依赖，规避 Gradle Module Metadata 默认 variant 不匹配 shadow variant 的问题
    compileOnly(files("libs/even-more-fish-plugin-2.4.3.jar"))
    // RequirementContext 构造器签名引用 YamlDocument，编译期需要此类在 classpath
    compileOnly("dev.dejvokep:boosted-yaml:1.3.7")
}

group = "top.miragedge.voidlure"
version = properties["project-version"] as String
description = "Void + Lava fishing addon for EvenMoreFish (EMF v2.4.2+)"

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

tasks {
    build {
        dependsOn(shadowJar)
    }
    shadowJar {
        archiveBaseName.set(project.name)
        archiveVersion.set(project.version.toString())
        archiveClassifier.set("")
    }
    withType<JavaCompile> {
        options.encoding = "UTF-8"
    }
    processResources {
        filteringCharset = "UTF-8"
        // 把 version 注入 plugin.yml
        expand("version" to project.version)
    }
}
