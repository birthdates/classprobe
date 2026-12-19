package io.github.birthdates.classprobe

import io.github.birthdates.classprobe.demo.DemoFixtures
import io.github.birthdates.classprobe.diff.ApiDiffEngine
import io.github.birthdates.classprobe.diff.Severity
import io.github.birthdates.classprobe.json.JsonWriter
import io.github.birthdates.classprobe.parser.ClassFileParser
import io.github.birthdates.classprobe.server.StudioServer
import java.nio.file.Path
import kotlin.system.exitProcess

fun main(args: Array<String>) {
    if (args.isEmpty()) {
        StudioServer(8484).start()
        return
    }

    when (args[0]) {
        "serve" -> {
            val port = flagValue(args, "--port")?.toIntOrNull() ?: 8484
            StudioServer(port).start()
        }
        "diff" -> {
            val json = args.contains("--json")
            val failOnBreaking = args.contains("--fail-on-breaking")
            val report = if (args.contains("--demo") || args.size < 3) {
                DemoFixtures.loadDemoReport()
            } else {
                val c1 = ClassFileParser.parseFile(Path.of(args[1]))
                val c2 = ClassFileParser.parseFile(Path.of(args[2]))
                ApiDiffEngine.diffClasses(listOf(c1), listOf(c2), args[1], args[2])
            }
            if (json) {
                println(JsonWriter.writeReport(report))
            } else {
                println("classprobe diff: ${report.baselineLabel} -> ${report.targetLabel}")
                println("Score: ${report.compatibilityScore}/100 | SemVer Bump: ${report.recommendedBump} | Bytecode Δ: ${if (report.totalBytecodeDelta >= 0) "+" else ""}${report.totalBytecodeDelta} B")
                println("Breaking: ${report.breakingCount} | Warnings: ${report.warningCount} | Additions: ${report.additionCount} | Info: ${report.infoCount}")
                println("----------------------------------------------------------------")
                for (c in report.changes) {
                    val badge = when (c.severity) {
                        Severity.BREAKING -> "[BREAKING]"
                        Severity.WARNING -> "[WARNING ]"
                        Severity.ADDITION -> "[ADDITION]"
                        Severity.INFO -> "[INFO    ]"
                    }
                    println("$badge ${c.className} :: ${c.member} (${c.category}) - ${c.message}")
                }
            }
            if (failOnBreaking && report.breakingCount > 0) exitProcess(2)
        }
        "inspect" -> {
            if (args.size < 2) {
                val snap = DemoFixtures.loadRealSelfSnapshot()
                println(JsonWriter.writeClassSnapshot(snap, includeInstructions = true))
            } else {
                val snap = ClassFileParser.parseFile(Path.of(args[1]))
                println(JsonWriter.writeClassSnapshot(snap, includeInstructions = true))
            }
        }
        else -> {
            println(
                """
                classprobe — JVM Bytecode & Binary API Compatibility Inspector

                Usage:
                  classprobe serve [--port 8484] [--demo]
                  classprobe diff <old.class> <new.class> [--json] [--fail-on-breaking]
                  classprobe diff --demo [--json]
                  classprobe inspect [file.class]
                """.trimIndent()
            )
        }
    }
}

private fun flagValue(args: Array<String>, name: String): String? {
    val idx = args.indexOf(name)
    return if (idx >= 0 && idx + 1 < args.size) args[idx + 1] else null
}
