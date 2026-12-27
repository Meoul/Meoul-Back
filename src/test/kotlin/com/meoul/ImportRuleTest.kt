package com.meoul

import com.meoul.architecture.ImportRule
import com.meoul.architecture.RestrictedTypeCandidate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ImportRuleTest {
    @Test
    fun `다른 도메인의 Entity 직접 참조를 탐지한다`() {
        val source =
            """
            package com.meoul.pin

            import com.meoul.pocket.Pocket

            class PinService
            """.trimIndent()

        val violations =
            ImportRule.findViolations(
                files = listOf(ImportRule.parse(source)),
                restrictedTypes = setOf("com.meoul.pocket.Pocket"),
            )

        assertEquals(1, violations.size)
    }

    @Test
    fun `다른 도메인의 Repository 직접 참조를 탐지한다`() {
        val source =
            """
            package com.meoul.pin

            import com.meoul.pocket.PocketRepository

            class PinService
            """.trimIndent()

        val violations =
            ImportRule.findViolations(
                files = listOf(ImportRule.parse(source)),
                restrictedTypes = setOf("com.meoul.pocket.PocketRepository"),
            )

        assertEquals(1, violations.size)
    }

    @Test
    fun `다른 도메인의 Controller 직접 참조를 탐지한다`() {
        val source =
            """
            package com.meoul.pin

            import com.meoul.pocket.PocketController

            class PinService
            """.trimIndent()

        val violations =
            ImportRule.findViolations(
                files = listOf(ImportRule.parse(source)),
                restrictedTypes = setOf("com.meoul.pocket.PocketController"),
            )

        assertEquals(1, violations.size)
    }

    @Test
    fun `다른 도메인의 Service 참조는 허용한다`() {
        val source =
            """
            package com.meoul.pin

            import com.meoul.pocket.PocketService

            class PinService
            """.trimIndent()

        val restrictedTypes =
            setOf(
                "com.meoul.pocket.Pocket",
                "com.meoul.pocket.PocketRepository",
                "com.meoul.pocket.PocketController",
            )

        val violations =
            ImportRule.findViolations(
                files = listOf(ImportRule.parse(source)),
                restrictedTypes = restrictedTypes,
            )

        assertTrue(violations.isEmpty())
    }

    @Test
    fun `global에서 도메인 패키지를 참조하면 탐지한다`() {
        val source =
            """
            package com.meoul.global.config

            import com.meoul.account.AccountService

            class GlobalConfig
            """.trimIndent()

        val violations =
            ImportRule.findViolations(
                files = listOf(ImportRule.parse(source)),
                restrictedTypes = emptySet(),
            )

        assertEquals(1, violations.size)
    }

    @Test
    fun `global에서 다른 하위 패키지를 참조해도 탐지한다`() {
        val source =
            """
            package com.meoul.global.security

            import com.meoul.pin.dto.PinResponse

            class SecurityConfig
            """.trimIndent()

        val violations =
            ImportRule.findViolations(
                files = listOf(ImportRule.parse(source)),
                restrictedTypes = emptySet(),
            )

        assertEquals(1, violations.size)
    }

    @Test
    fun `같은 도메인의 Entity 참조는 허용한다`() {
        val source =
            """
            package com.meoul.pin

            import com.meoul.pin.Pin

            class PinService
            """.trimIndent()

        val violations =
            ImportRule.findViolations(
                files = listOf(ImportRule.parse(source)),
                restrictedTypes = setOf("com.meoul.pin.Pin"),
            )

        assertTrue(violations.isEmpty())
    }

    @Test
    fun `다른 도메인의 wildcard import에서 제한 타입을 탐지한다`() {
        val source =
            """
            package com.meoul.pin

            import com.meoul.pocket.*

            class PinService
            """.trimIndent()

        val violations =
            ImportRule.findViolations(
                files = listOf(ImportRule.parse(source)),
                restrictedTypes =
                    setOf(
                        "com.meoul.pocket.Pocket",
                        "com.meoul.pocket.PocketRepository",
                    ),
            )

        assertEquals(1, violations.size)
    }

    @Test
    fun `다른 도메인의 alias import에서도 제한 타입을 탐지한다`() {
        val source =
            """
            package com.meoul.pin

            import com.meoul.pocket.Pocket as SharedPocket

            class PinService
            """.trimIndent()

        val violations =
            ImportRule.findViolations(
                files = listOf(ImportRule.parse(source)),
                restrictedTypes = setOf("com.meoul.pocket.Pocket"),
            )

        assertEquals(1, violations.size)
    }

    @Test
    fun `import 없이 완전 수식 Entity 참조를 사용해도 탐지한다`() {
        val source =
            """
            package com.meoul.pin

            class PinService(
                val pocket: com.meoul.pocket.Pocket,
            )
            """.trimIndent()

        val violations =
            ImportRule.findViolations(
                files = listOf(ImportRule.parse(source)),
                restrictedTypes = setOf("com.meoul.pocket.Pocket"),
            )

        assertEquals(1, violations.size)
    }

    @Test
    fun `import 없이 global에서 도메인 타입을 참조해도 탐지한다`() {
        val source =
            """
            package com.meoul.global.config

            class GlobalConfig(
                val service: com.meoul.account.AccountService,
            )
            """.trimIndent()

        val violations =
            ImportRule.findViolations(
                files = listOf(ImportRule.parse(source)),
                restrictedTypes = emptySet(),
            )

        assertEquals(1, violations.size)
    }

    @Test
    fun `Entity Repository Controller를 제한 대상으로 수집한다`() {
        val restrictedTypes =
            ImportRule.findRestrictedTypes(
                listOf(
                    RestrictedTypeCandidate(
                        fullyQualifiedName = "com.meoul.pocket.Pocket",
                        isClass = true,
                        isEntity = true,
                    ),
                    RestrictedTypeCandidate(
                        fullyQualifiedName = "com.meoul.pocket.PocketRepository",
                        isClass = false,
                    ),
                    RestrictedTypeCandidate(
                        fullyQualifiedName = "com.meoul.pocket.PocketController",
                        isClass = true,
                        isRestController = true,
                    ),
                    RestrictedTypeCandidate(
                        fullyQualifiedName = "com.meoul.pocket.PinController",
                        isClass = true,
                    ),
                    RestrictedTypeCandidate(
                        fullyQualifiedName = "com.meoul.pocket.AnotherRepository",
                        isClass = true,
                    ),
                ),
            )

        assertEquals(
            setOf(
                "com.meoul.pocket.Pocket",
                "com.meoul.pocket.PocketRepository",
                "com.meoul.pocket.PocketController",
                "com.meoul.pocket.AnotherRepository",
                "com.meoul.pocket.PinController",
            ),
            restrictedTypes,
        )
    }

    @Test
    fun `주석과 문자열에 작성된 제한 타입은 참조로 판단하지 않는다`() {
        val source =
            """
            package com.meoul.pin

            // com.meoul.pocket.Pocket

            /*
             * com.meoul.pocket.Pocket
             */

            class PinService {
                val description = "com.meoul.pocket.Pocket"
            }
            """.trimIndent()

        val violations =
            ImportRule.findViolations(
                files = listOf(ImportRule.parse(source)),
                restrictedTypes = setOf("com.meoul.pocket.Pocket"),
            )

        assertTrue(violations.isEmpty())
    }

    @Test
    fun `CR 줄바꿈으로 끝나는 줄 주석 뒤의 코드도 검사한다`() {
        val source =
            "package com.meoul.pin\n" +
                "// comment\r" +
                "class PinService(val pocket: com.meoul.pocket.Pocket)"

        val violations =
            ImportRule.findViolations(
                files = listOf(ImportRule.parse(source)),
                restrictedTypes = setOf("com.meoul.pocket.Pocket"),
            )

        assertEquals(1, violations.size)
    }

    @Test
    fun `raw 문자열 종료부의 연속 따옴표 뒤에 있는 코드도 검사한다`() {
        val rawString = "\"\"\"q\"\"\"\""
        val source =
            """
            package com.meoul.pin

            val text = $rawString
            class PinService(val pocket: com.meoul.pocket.Pocket)
            """.trimIndent()

        val violations =
            ImportRule.findViolations(
                files = listOf(ImportRule.parse(source)),
                restrictedTypes = setOf("com.meoul.pocket.Pocket"),
            )

        assertEquals(1, violations.size)
    }

    @Test
    fun `문자열 템플릿 내부의 완전 수식 타입 참조를 탐지한다`() {
        val source =
            """
            package com.meoul.pin

            val description = "${'$'}{run {
                val text = "nested string"
                com.meoul.order.entity.Order::class.simpleName
            }}"
            """.trimIndent()

        val violations =
            ImportRule.findViolations(
                files = listOf(ImportRule.parse(source)),
                restrictedTypes = setOf("com.meoul.order.entity.Order"),
            )

        assertEquals(1, violations.size)
    }

    @Test
    fun `완전 수식 타입 참조의 점 주변 줄바꿈을 허용한다`() {
        val source =
            """
            package com.meoul.pin

            class PinService(
                val pocket: com.meoul.pocket.
                    Pocket,
            )
            """.trimIndent()

        val violations =
            ImportRule.findViolations(
                files = listOf(ImportRule.parse(source)),
                restrictedTypes = setOf("com.meoul.pocket.Pocket"),
            )

        assertEquals(1, violations.size)
    }

    @Test
    fun `global의 주석과 문자열에 작성된 도메인 타입은 참조로 판단하지 않는다`() {
        val source =
            """
            package com.meoul.global.config

            // com.meoul.account.AccountService

            class GlobalConfig {
                val description = "com.meoul.account.AccountService"
            }
            """.trimIndent()

        val violations =
            ImportRule.findViolations(
                files = listOf(ImportRule.parse(source)),
                restrictedTypes = emptySet(),
            )

        assertTrue(violations.isEmpty())
    }

    @Test
    fun `global에서 점 주변 줄바꿈이 있는 도메인 타입 참조를 탐지한다`() {
        val source =
            """
            package com.meoul.global.config

            class GlobalConfig(
                val service: com.meoul.
                    account.AccountService,
            )
            """.trimIndent()

        val violations =
            ImportRule.findViolations(
                files = listOf(ImportRule.parse(source)),
                restrictedTypes = emptySet(),
            )

        assertEquals(1, violations.size)
    }

    @Test
    fun `제한 타입의 멤버 import도 탐지한다`() {
        val source =
            """
            package com.meoul.pin

            import com.meoul.pocket.Pocket.Companion.create

            class PinService
            """.trimIndent()

        val violations =
            ImportRule.findViolations(
                files = listOf(ImportRule.parse(source)),
                restrictedTypes = setOf("com.meoul.pocket.Pocket"),
            )

        assertEquals(1, violations.size)
    }

    @Test
    fun `다른 도메인의 중첩 제한 타입 참조를 탐지한다`() {
        val source =
            """
            package com.meoul.pin

            import com.meoul.account.Outer.Inner

            class PinService
            """.trimIndent()

        val violations =
            ImportRule.findViolations(
                files = listOf(ImportRule.parse(source)),
                restrictedTypes = setOf("com.meoul.account.Outer.Inner"),
            )

        assertEquals(1, violations.size)
    }

    @Test
    fun `서로 다른 파일에서 발생한 동일한 위반을 각각 유지한다`() {
        val firstSource =
            """
            package com.meoul.pin

            import com.meoul.pocket.Pocket

            class PinService
            """.trimIndent()

        val secondSource =
            """
            package com.meoul.pin

            import com.meoul.pocket.Pocket

            class AnotherPinService
            """.trimIndent()

        val violations =
            ImportRule.findViolations(
                files =
                    listOf(
                        ImportRule.parse(
                            source = firstSource,
                            filePath = "src/main/kotlin/com/meoul/pin/PinService.kt",
                        ),
                        ImportRule.parse(
                            source = secondSource,
                            filePath = "src/main/kotlin/com/meoul/pin/AnotherPinService.kt",
                        ),
                    ),
                restrictedTypes = setOf("com.meoul.pocket.Pocket"),
            )

        assertEquals(2, violations.size)
        assertEquals(
            setOf(
                "src/main/kotlin/com/meoul/pin/PinService.kt",
                "src/main/kotlin/com/meoul/pin/AnotherPinService.kt",
            ),
            violations.map { it.sourceFilePath }.toSet(),
        )
    }
}
