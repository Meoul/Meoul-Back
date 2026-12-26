
package com.meoul

import com.lemonappdev.konsist.api.Konsist
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DependencyDirectionTest {

    private val scope = Konsist.scopeFromProduction()

    /**
     * 운영 코드에 @Entity 클래스가 하나 이상 존재하는지 검사한다.
     */
    @Test
    fun `운영 코드에서 Entity를 하나 이상 발견해야 한다`() {
        val entities = scope
            .classes()
            .filter { it.hasAnnotationWithName("Entity") }

        assertTrue(
            entities.isNotEmpty(),
            "운영 코드에서 @Entity 클래스를 하나도 찾지 못했습니다.",
        )
    }

    /**
     * 다른 도메인의 Entity, Repository, Controller를
     * 직접 참조하지 않는지 검사한다.
     */
    @Test
    fun `다른 도메인의 Entity Repository Controller를 직접 참조하지 않는다`() {
        val restrictedTypes = findRestrictedTypes()

        val violations = scope.files.flatMap { file ->
            val sourcePackage = file.packagee?.name ?: return@flatMap emptyList()

            val sourceDomain = domainOf(sourcePackage)
                ?: return@flatMap emptyList()

            file.imports.mapNotNull { imported ->
                val importedName = imported.name
                val targetDomain = domainOfImport(importedName)

                val isCrossDomain =
                    targetDomain != null &&
                        targetDomain != sourceDomain

                val isRestrictedImport =
                    restrictedTypes.any { restrictedType ->
                        importedName == restrictedType ||
                            importedName == "${restrictedType.substringBeforeLast(".")}.*"
                    }

                if (sourceDomain != "global" &&
                    isCrossDomain &&
                    isRestrictedImport
                ) {
                    "$sourcePackage -> $importedName"
                } else {
                    null
                }
            }
        }

        assertTrue(
            violations.isEmpty(),
            "다른 도메인의 Entity, Repository, Controller를 직접 참조하고 있습니다: $violations",
        )
    }

    /**
     * global 패키지에서 도메인 패키지를 참조하지 않는지 검사한다.
     */
    @Test
    fun `global 패키지는 도메인 패키지를 참조하지 않는다`() {
        val violations = scope.files.flatMap { file ->
            val sourcePackage = file.packagee?.name ?: return@flatMap emptyList()

            if (domainOf(sourcePackage) != "global") {
                return@flatMap emptyList()
            }

            file.imports.mapNotNull { imported ->
                val importedName = imported.name
                val targetDomain = domainOfImport(importedName)

                if (targetDomain != null && targetDomain != "global") {
                    "$sourcePackage -> $importedName"
                } else {
                    null
                }
            }
        }

        assertTrue(
            violations.isEmpty(),
            "global 패키지에서 도메인 패키지를 참조하고 있습니다: $violations",
        )
    }

    /**
     * Entity 클래스가 Service 또는 Controller를 import하지 않는지 검사한다.
     */
    @Test
    fun `Entity는 Service 또는 Controller를 참조하지 않는다`() {
        val entityFiles = scope
            .classes()
            .filter { it.hasAnnotationWithName("Entity") }
            .map { it.path }
            .toSet()

        val violations = scope.files
            .filter { it.path in entityFiles }
            .flatMap { file ->
                file.imports.mapNotNull { imported ->
                    val importedName = imported.name
                    val importedType = importedName.substringAfterLast(".")

                    if (
                        importedType.endsWith("Service") ||
                        importedType.endsWith("Controller")
                    ) {
                        "${file.path} -> $importedName"
                    } else {
                        null
                    }
                }
            }

        assertTrue(
            violations.isEmpty(),
            "Entity에서 Service 또는 Controller를 참조하고 있습니다: $violations",
        )
    }

    /**
     * 다른 도메인에서 직접 참조할 수 없는 타입을 수집한다.
     *
     * Entity: @Entity 클래스
     * Repository: 이름이 Repository로 끝나는 인터페이스
     * Controller: 이름이 Controller로 끝나는 클래스
     */
    private fun findRestrictedTypes(): Set<String> {
        val entityAndControllerTypes = scope
            .classes()
            .filter {
                it.hasAnnotationWithName("Entity") ||
                    it.hasAnnotationWithName("RestController")
            }
            .mapNotNull { declaration ->
                declaration.packagee?.name?.let { packageName ->
                    "$packageName.${declaration.name}"
                }
            }

        val repositoryTypes = scope
            .interfaces()
            .filter { it.name.endsWith("Repository") }
            .mapNotNull { declaration ->
                declaration.packagee?.name?.let { packageName ->
                    "$packageName.${declaration.name}"
                }
            }

        return (entityAndControllerTypes + repositoryTypes).toSet()
    }

    /**
     * com.meoul.{domain} 패키지에서 domain을 추출한다.
     */
    private fun domainOf(packageName: String): String? {
        if (!packageName.startsWith(BASE_PACKAGE_PREFIX)) {
            return null
        }

        return packageName
            .removePrefix(BASE_PACKAGE_PREFIX)
            .substringBefore(".")
    }

    /**
     * import 경로에서 도메인을 추출한다.
     */
    private fun domainOfImport(importName: String): String? {
        if (!importName.startsWith(BASE_PACKAGE_PREFIX)) {
            return null
        }

        return importName
            .removePrefix(BASE_PACKAGE_PREFIX)
            .substringBefore(".")
    }

    companion object {
        private const val BASE_PACKAGE_PREFIX = "com.meoul."
    }
}
