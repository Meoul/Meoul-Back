
package com.meoul.architecture

data class SourceFile(
    val packageName: String,
    val imports: List<String>,
    val content: String,
)

data class ImportViolation(
    val sourcePackage: String,
    val importedType: String,
    val reason: String,
)

object ImportRule {

    private val packageRegex =
        Regex("""(?m)^\s*package\s+([\w.]+)""")

    private val importRegex =
        Regex("""(?m)^\s*import\s+([\w.*]+)""")

    private val declarationRegex =
        Regex("""\b(?:class|interface|object)\s+([A-Za-z_]\w*)""")

    private val entityRegex =
        Regex(
            """@(?:jakarta\.persistence\.)?Entity\b[\s\S]*?\bclass\s+([A-Za-z_]\w*)""",
        )

    private val restControllerRegex =
        Regex(
            """@RestController\b\s*\bclass\s+([A-Za-z_]\w*)""",
        )

    fun parse(source: String): SourceFile {
        val packageName = packageRegex
            .find(source)
            ?.groupValues
            ?.get(1)
            ?: error("Kotlin 파일에서 package 선언을 찾을 수 없습니다.")

        val imports = importRegex
            .findAll(source)
            .map { it.groupValues[1] }
            .toList()

        return SourceFile(
            packageName = packageName,
            imports = imports,
            content = source,
        )
    }

    /**
     * Entity, Repository, Controller를 외부 도메인에서
     * 직접 참조할 수 없는 타입으로 수집한다.
     */
    fun findRestrictedTypes(files: List<SourceFile>): Set<String> =
        files.flatMap { file ->
            val entityNames = entityRegex
                .findAll(file.content)
                .map { it.groupValues[1] }
                .toSet()

            val restControllerNames = restControllerRegex
                .findAll(file.content)
                .map { it.groupValues[1] }
                .toSet()

            declarationRegex
                .findAll(file.content)
                .map { it.groupValues[1] }
                .filter { name ->
                    name in entityNames ||
                        name in restControllerNames ||
                        name.endsWith("Repository")
                }
                .map { "${file.packageName}.$it" }
                .toList()
        }.toSet()

    /**
     * 도메인 간 의존성과 Entity의 금지된 참조를 검사한다.
     */
    fun findViolations(
        files: List<SourceFile>,
        restrictedTypes: Set<String>,
    ): List<ImportViolation> =
        files.flatMap { file ->
            val sourceDomain = domainOf(file.packageName)

            file.imports.mapNotNull { imported ->
                val targetDomain = domainOfImport(imported)

                val isGlobalImportViolation =
                    sourceDomain == "global" &&
                        targetDomain != null &&
                        targetDomain != "global"

                val isCrossDomainRestrictedImport =
                    sourceDomain != null &&
                        sourceDomain != "global" &&
                        targetDomain != null &&
                        targetDomain != sourceDomain &&
                        importsRestrictedType(imported, restrictedTypes)

                when {
                    isGlobalImportViolation -> ImportViolation(
                        sourcePackage = file.packageName,
                        importedType = imported,
                        reason = "global 패키지는 도메인 패키지를 참조할 수 없습니다.",
                    )

                    isCrossDomainRestrictedImport -> ImportViolation(
                        sourcePackage = file.packageName,
                        importedType = imported,
                        reason = "다른 도메인의 Entity, Repository, Controller를 직접 참조할 수 없습니다.",
                    )

                    else -> null
                }
            }
        }

    private fun domainOf(packageName: String): String? {
        if (!packageName.startsWith(BASE_PACKAGE_PREFIX)) {
            return null
        }

        return packageName
            .removePrefix(BASE_PACKAGE_PREFIX)
            .substringBefore(".")
    }

    private fun domainOfImport(imported: String): String? {
        if (!imported.startsWith(BASE_PACKAGE_PREFIX)) {
            return null
        }

        return imported
            .removePrefix(BASE_PACKAGE_PREFIX)
            .substringBefore(".")
    }

    /**
     * 단일 import, wildcard import 모두 검사한다.
     *
     * alias import는 import 경로 자체를 기준으로 검사한다.
     */
    private fun importsRestrictedType(
        imported: String,
        restrictedTypes: Set<String>,
    ): Boolean =
        restrictedTypes.any { restrictedType ->
            imported == restrictedType ||
                imported == "${restrictedType.substringBeforeLast(".")}.*"
        }

    private const val BASE_PACKAGE_PREFIX = "com.meoul."
}
