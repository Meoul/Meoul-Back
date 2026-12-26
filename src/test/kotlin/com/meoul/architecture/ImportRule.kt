
package com.meoul.architecture

data class SourceImport(
    val name: String,
    val isWildcard: Boolean = false,
)

data class SourceFile(
    val packageName: String,
    val imports: List<SourceImport>,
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
            """@RestController\b[\s\S]*?\bclass\s+([A-Za-z_]\w*)""",
        )

    fun parse(source: String): SourceFile {
        val packageName =
            packageRegex
                .find(source)
                ?.groupValues
                ?.get(1)
                ?: error("Kotlin 파일에서 package 선언을 찾을 수 없습니다.")

        val imports =
            importRegex
                .findAll(source)
                .map { match ->
                    val importName = match.groupValues[1]

                    SourceImport(
                        name = importName.removeSuffix(".*"),
                        isWildcard = importName.endsWith(".*"),
                    )
                }.toList()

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
        files
            .flatMap { file ->
                val entityNames =
                    entityRegex
                        .findAll(file.content)
                        .map { it.groupValues[1] }
                        .toSet()

                val restControllerNames =
                    restControllerRegex
                        .findAll(file.content)
                        .map { it.groupValues[1] }
                        .toSet()

                declarationRegex
                    .findAll(file.content)
                    .map { it.groupValues[1] }
                    .filter { name ->
                        name in entityNames ||
                            name in restControllerNames ||
                            name.endsWith("Repository") ||
                            name.endsWith("Controller")
                    }.map { "${file.packageName}.$it" }
                    .toSet()
            }.toSet()

    /**
     * 도메인 간 의존성과 global 패키지의 도메인 참조를 검사한다.
     * import 및 완전 수식 타입 참조를 모두 검사한다.
     */
    fun findViolations(
        files: List<SourceFile>,
        restrictedTypes: Set<String>,
    ): List<ImportViolation> =
        files
            .flatMap { file ->
                val sourceDomain = domainOf(file.packageName)

                val importViolations =
                    file.imports.mapNotNull { imported ->
                        val targetDomain = domainOfImport(imported.name)

                        when {
                            sourceDomain == "global" &&
                                targetDomain != null &&
                                targetDomain != "global" ->
                                ImportViolation(
                                    sourcePackage = file.packageName,
                                    importedType = imported.name,
                                    reason = "global 패키지는 도메인 패키지를 참조할 수 없습니다.",
                                )

                            sourceDomain != null &&
                                sourceDomain != "global" &&
                                targetDomain != null &&
                                targetDomain != sourceDomain &&
                                importsRestrictedType(imported, restrictedTypes) ->
                                ImportViolation(
                                    sourcePackage = file.packageName,
                                    importedType = imported.name,
                                    reason = "다른 도메인의 Entity, Repository, Controller를 직접 참조할 수 없습니다.",
                                )

                            else -> null
                        }
                    }

                val codeContent =
                    file.content
                        .lineSequence()
                        .filterNot {
                            it.trimStart().startsWith("import ") ||
                                it.trimStart().startsWith("package ")
                        }.joinToString("\n")

                val qualifiedViolations =
                    restrictedTypes.mapNotNull { restrictedType ->
                        val targetDomain = domainOfImport(restrictedType)

                        if (
                            sourceDomain != null &&
                            sourceDomain != "global" &&
                            targetDomain != null &&
                            targetDomain != sourceDomain &&
                            Regex("""\b${Regex.escape(restrictedType)}\b""")
                                .containsMatchIn(codeContent)
                        ) {
                            ImportViolation(
                                sourcePackage = file.packageName,
                                importedType = restrictedType,
                                reason = "다른 도메인의 Entity, Repository, Controller를 직접 참조할 수 없습니다.",
                            )
                        } else {
                            null
                        }
                    }

                val globalQualifiedViolations =
                    if (sourceDomain == "global") {
                        Regex("""\bcom\.meoul\.(?!global(?:\.|\b))[\w.]+""")
                            .findAll(codeContent)
                            .map { match ->
                                ImportViolation(
                                    sourcePackage = file.packageName,
                                    importedType = match.value,
                                    reason = "global 패키지는 도메인 패키지를 참조할 수 없습니다.",
                                )
                            }.toList()
                    } else {
                        emptyList()
                    }

                importViolations +
                    qualifiedViolations +
                    globalQualifiedViolations
            }.distinct()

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
     * 단일 import, wildcard import, alias import를 검사한다.
     */
    private fun importsRestrictedType(
        imported: SourceImport,
        restrictedTypes: Set<String>,
    ): Boolean =
        restrictedTypes.any { restrictedType ->
            if (imported.isWildcard) {
                imported.name == restrictedType.substringBeforeLast(".")
            } else {
                imported.name == restrictedType
            }
        }

    private const val BASE_PACKAGE_PREFIX = "com.meoul."
}
