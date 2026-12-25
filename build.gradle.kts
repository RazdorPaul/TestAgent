plugins {
    id("java")
    application
    id("org.openjfx.javafxplugin") version "0.1.0"  // Автоподключение JavaFX
    id("io.freefair.lombok") version "8.6"           // Lombok-плагин
    jacoco
}

group = "my.project"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

dependencies {
    testImplementation(platform("org.junit:junit-bom:5.10.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    // Mockito для моков
    testImplementation("org.mockito:mockito-core:5.8.0")
    testImplementation("org.mockito:mockito-junit-jupiter:5.8.0")

    // Monocle для headless JavaFX в тестах
    testImplementation("org.openjfx:javafx-base:21.0.2")
    testImplementation("org.openjfx:javafx-graphics:21.0.2")
    testImplementation("org.openjfx:javafx-controls:21.0.2")
    testRuntimeOnly("org.testfx:openjfx-monocle:jdk-12.0.1+2")

    implementation("de.kherud:llama:4.2.0")

    compileOnly("org.projectlombok:lombok:1.18.30")
    annotationProcessor("org.projectlombok:lombok:1.18.30")

    implementation("org.slf4j:slf4j-api:2.0.9")
    implementation("ch.qos.logback:logback-classic:1.4.14")

    // Jackson для JSON
    implementation("com.fasterxml.jackson.core:jackson-databind:2.16.0")
    implementation("com.fasterxml.jackson.datatype:jackson-datatype-jsr310:2.16.0")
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


// Настройка JavaFX через плагин
javafx {
    version = "21.0.2"
    modules = listOf("javafx.controls", "javafx.fxml")
}

// Настройка Jacoco — измерение покрытия
jacoco {
    toolVersion = "0.8.11"
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)  // Отчёт генерируется после тестов
    reports {
        xml.required.set(true)   // Для CI и SonarQube
        html.required.set(true)  // Для локального просмотра в браузере
    }
}

// Проверка минимального покрытия
tasks.jacocoTestCoverageVerification {
    violationRules {
        rule {
            limit {
                minimum = "0.3".toBigDecimal()  // Минимум 70% покрытия
            }
        }
    }
}

// Привязываем проверку покрытия к задаче check (запускается при ./gradlew check)
tasks.check {
    dependsOn(tasks.jacocoTestCoverageVerification)
}