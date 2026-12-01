plugins { kotlin("jvm"); kotlin("plugin.serialization") }
kotlin { jvmToolchain(21) }
dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
    testImplementation(kotlin("test-junit"))
    testImplementation("junit:junit:4.13.2")
}

tasks.register<JavaExec>("emitEvaluationPredictions") {
    dependsOn(tasks.testClasses)
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("org.scamshield.core.EvaluationMainKt")
    args(rootProject.file("evaluation/cases.jsonl").absolutePath,
        rootProject.file("build/evaluation/predictions.jsonl").absolutePath)
}
