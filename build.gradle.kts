plugins {
    id("net.voxelyn.mod")
}

version = providers.gradleProperty("modVersion").get()
group = "net.voxelyn.entitymodels"

tasks.jar {
    archiveBaseName.set("voxelyn-entity-models")
    from("LICENSE", "NOTICE.md")
}
