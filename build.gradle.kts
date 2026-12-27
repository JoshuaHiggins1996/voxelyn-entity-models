plugins {
    id("net.voxelyn.mod")
}

version = providers.gradleProperty("modVersion").get()
group = "net.voxelyn.entitymodels"

repositories {
    mavenCentral()
}

dependencies {
    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    // The code under test uses the game's own classes; tests run against the same copies.
    testImplementation(files(sourceSets.main.map { it.compileClasspath }))
}

tasks.test {
    useJUnitPlatform()
}

tasks.jar {
    archiveBaseName.set("voxelyn-entity-models")
    from("LICENSE", "NOTICE.md")
}
