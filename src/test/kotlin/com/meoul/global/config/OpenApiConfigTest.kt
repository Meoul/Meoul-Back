package com.meoul.global.config

import com.meoul.TestcontainersConfiguration
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import kotlin.test.Test

@SpringBootTest(
    properties = [
        "springdoc.api-docs.enabled=true",
        "springdoc.swagger-ui.enabled=true",
    ],
)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class OpenApiConfigTest(
    @Autowired private val mvc: MockMvc,
) {
    @Test
    fun `문서를 켜면 토큰 없이 Swagger 화면과 API 목록이 열린다`() {
        mvc.get("/swagger-ui/index.html").andExpect { status { isOk() } }
        mvc.get("/v3/api-docs").andExpect {
            status { isOk() }
            jsonPath("$.paths['/me'].get") { exists() }
            jsonPath("$.components.securitySchemes.bearerAuth.scheme") { value("bearer") }
        }
    }

    @Test
    fun `서버가 토큰에서 읽는 사용자 번호는 입력칸으로 나오지 않는다`() {
        mvc.get("/v3/api-docs").andExpect {
            jsonPath("$.paths['/me'].get.parameters") { doesNotExist() }
        }
    }

    @Test
    fun `응답 필드 이름이 실제 응답과 같다`() {
        mvc.get("/v3/api-docs").andExpect {
            jsonPath("$.components.schemas.UserResponse.properties.isAdmin") { exists() }
            jsonPath("$.components.schemas.UserResponse.properties.admin") { doesNotExist() }
        }
    }

    @Test
    fun `YAML 문서도 토큰 없이 열린다`() {
        mvc.get("/v3/api-docs.yaml").andExpect { status { isOk() } }
    }

    @Test
    fun `로그인과 토큰 갱신에는 자물쇠가 없고 로그아웃에는 있다`() {
        mvc.get("/v3/api-docs").andExpect {
            jsonPath("$.security[0].bearerAuth") { exists() }
            jsonPath("$.paths['/auth/social'].post.security") { isEmpty() }
            jsonPath("$.paths['/auth/refresh'].post.security") { isEmpty() }
            jsonPath("$.paths['/auth/logout'].post.security") { doesNotExist() }
        }
    }
}
