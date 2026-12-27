
package com.meoul.architecture

data class SourceImport(
    val name: String,
    val isWildcard: Boolean = false,
)

data class SourceFile(
    val packageName: String,
    val imports: List<SourceImport>,
    val content: String,
    val filePath: String = "<unknown>",
)

data class ImportViolation(
    val sourceFilePath: String,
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

    fun parse(
        source: String,
        filePath: String = "<unknown>",
    ): SourceFile {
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
            filePath = filePath,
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
                                    sourceFilePath = file.filePath,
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
                                    sourceFilePath = file.filePath,
                                    importedType = imported.name,
                                    reason = "다른 도메인의 Entity, Repository, Controller를 직접 참조할 수 없습니다.",
                                )

                            else -> null
                        }
                    }

                val codeContent =
                    maskCommentsAndStrings(file.content)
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
                            qualifiedTypeRegex(restrictedType)
                                .containsMatchIn(codeContent)
                        ) {
                            ImportViolation(
                                sourcePackage = file.packageName,
                                sourceFilePath = file.filePath,
                                importedType = restrictedType,
                                reason = "다른 도메인의 Entity, Repository, Controller를 직접 참조할 수 없습니다.",
                            )
                        } else {
                            null
                        }
                    }

                val globalQualifiedViolations =
                    if (sourceDomain == "global") {
                        Regex(
                            """(?<![\w])com\s*\.\s*meoul\s*\.\s*(?!global(?:\s*\.\s*|\b))[\w]+(?:\s*\.\s*[\w]+)*""",
                        ).findAll(codeContent)
                            .map { match ->
                                ImportViolation(
                                    sourcePackage = file.packageName,
                                    sourceFilePath = file.filePath,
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
                imported.name == restrictedType ||
                    imported.name.startsWith("$restrictedType.")
            }
        }

    private const val BASE_PACKAGE_PREFIX = "com.meoul."

    private fun maskCommentsAndStrings(source: String): String {
        val result = source.toCharArray()
        var index = 0
        var blockCommentDepth = 0
        var inLineComment = false
        var stringDelimiter: String? = null
        var inCharLiteral = false

        fun mask(position: Int) {
            if (result[position] != '\n' && result[position] != '\r') {
                result[position] = ' '
            }
        }

        while (index < result.size) {
            when {
                blockCommentDepth > 0 -> {
                    when {
                        source.startsWith("/*", index) -> {
                            mask(index)
                            mask(index + 1)
                            blockCommentDepth++
                            index += 2
                        }

                        source.startsWith("*/", index) -> {
                            mask(index)
                            mask(index + 1)
                            blockCommentDepth--
                            index += 2
                        }

                        else -> {
                            mask(index)
                            index++
                        }
                    }
                }

                inLineComment -> {
                    if (source[index] == '\n') {
                        inLineComment = false
                    } else {
                        mask(index)
                    }
                    index++
                }

                stringDelimiter != null -> {
                    when {
                        stringDelimiter == "\"\"\"" &&
                            source.startsWith("\"\"\"", index) -> {
                            repeat(3) { mask(index + it) }
                            index += 3
                            stringDelimiter = null
                        }

                        stringDelimiter == "\"" && source[index] == '\\' -> {
                            mask(index)
                            if (index + 1 < result.size) {
                                mask(index + 1)
                            }
                            index += 2
                        }

                        stringDelimiter == "\"" && source[index] == '"' -> {
                            mask(index)
                            index++
                            stringDelimiter = null
                        }

                        else -> {
                            mask(index)
                            index++
                        }
                    }
                }

                inCharLiteral -> {
                    when {
                        source[index] == '\\' -> {
                            mask(index)
                            if (index + 1 < result.size) {
                                mask(index + 1)
                            }
                            index += 2
                        }

                        source[index] == '\'' -> {
                            mask(index)
                            index++
                            inCharLiteral = false
                        }

                        else -> {
                            mask(index)
                            index++
                        }
                    }
                }

                source.startsWith("//", index) -> {
                    mask(index)
                    mask(index + 1)
                    index += 2
                    inLineComment = true
                }

                source.startsWith("/*", index) -> {
                    mask(index)
                    mask(index + 1)
                    index += 2
                    blockCommentDepth++
                }

                source.startsWith("\"\"\"", index) -> {
                    repeat(3) { mask(index + it) }
                    index += 3
                    stringDelimiter = "\"\"\""
                }

                source[index] == '"' -> {
                    mask(index)
                    index++
                    stringDelimiter = "\""
                }

                source[index] == '\'' -> {
                    mask(index)
                    index++
                    inCharLiteral = true
                }

                else -> index++
            }
        }

        return String(result)
    }

    private fun qualifiedTypeRegex(qualifiedName: String): Regex {
        val pattern =
            qualifiedName
                .split(".")
                .joinToString("""\s*\.\s*""") { Regex.escape(it) }

        return Regex("""(?<![\w])$pattern(?![\w])""")
    }
}
