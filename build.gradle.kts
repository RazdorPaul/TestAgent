plugins {
    id("java")
    application

}

group = "my.project"
version = "1.0-SNAPSHOT"
val javafxSDKPath = "/home/kaiser15/javafx-sdk-21.0.12"

repositories {
    mavenCentral()
}

dependencies {
    testImplementation(platform("org.junit:junit-bom:5.10.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    implementation("de.kherud:llama:4.2.0")
    implementation(fileTree(mapOf("dir" to "$javafxSDKPath/lib", "include" to listOf("*.jar"))))
}

tasks.test {
    useJUnitPlatform()
}

application {
    mainClass = "my.project.MainApp"
}

java{
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

tasks.withType<JavaExec> {
    jvmArgs = listOf(
        "--module-path", "$javafxSDKPath/lib",
        "--add-modules", "javafx.controls,javafx.fxml"
    )
}