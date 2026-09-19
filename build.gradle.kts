plugins {
    id("java")
    application

}

group = "my.project"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

dependencies {
    testImplementation(platform("org.junit:junit-bom:5.10.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    implementation("de.kherud:llama:3.5.0")
}

tasks.test {
    useJUnitPlatform()
}

application {
    mainClass = "my.project.TestAgent"
}