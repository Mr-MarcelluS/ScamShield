package org.scamshield.core

import java.io.File
import kotlinx.serialization.json.*

/** Offline synthetic evaluation entry point, deliberately outside the pure production module sources. */
fun main(args: Array<String>) {
    require(args.size == 2)
    val service = ReviewService()
    val output = File(args[1]); output.parentFile.mkdirs()
    output.bufferedWriter().use { writer ->
        File(args[0]).useLines { lines -> lines.filter { it.isNotBlank() }.forEach { line ->
            val row = ContractJson.format.parseToJsonElement(line).jsonObject
            val text = row.getValue("text").jsonPrimitive.content
            val language = row.getValue("declaredLanguage").jsonPrimitive.content
            val prediction = service.review(AnalysisInput(text, language))
            check(prediction is Outcome.Success) { "Evaluation fixture rejected: ${row.getValue("id")}" }
            val result = prediction.value.analysis
            val record = buildJsonObject {
                put("id", row.getValue("id"))
                put("band", result.band.name)
                put("coverage", result.coverage.name)
                put("rulesVersion", result.rulesVersion)
                put("categories", JsonArray(result.indicators.map { JsonPrimitive(it.category.name) }.distinct()))
                put("limitations", JsonArray(result.limitations.map { JsonPrimitive(it) }))
            }
            writer.appendLine(record.toString())
        } }
    }
    println("Wrote synthetic rule predictions to ${output.name}; no network or model tuning performed.")
}
