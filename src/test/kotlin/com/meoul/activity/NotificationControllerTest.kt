package com.meoul.activity

import com.meoul.TestcontainersConfiguration
import com.meoul.account.AppUser
import com.meoul.account.AppUserRepository
import com.meoul.account.RefreshTokenRepository
import com.meoul.account.SocialProvider
import com.meoul.account.TokenService
import com.meoul.account.UserRole
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.hamcrest.Matchers.contains
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.transaction.IllegalTransactionStateException
import org.springframework.transaction.support.TransactionTemplate
import java.time.Duration
import java.time.Instant
import kotlin.test.Test

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration::class)
class NotificationControllerTest(
    @Autowired private val mvc: MockMvc,
    @Autowired private val tokenService: TokenService,
    @Autowired private val notificationService: NotificationService,
    @Autowired private val notificationRepository: NotificationRepository,
    @Autowired private val appUserRepository: AppUserRepository,
    @Autowired private val refreshTokenRepository: RefreshTokenRepository,
    @Autowired private val transactionTemplate: TransactionTemplate,
    @Autowired private val jdbcTemplate: JdbcTemplate,
) {
    private lateinit var user: AppUser
    private lateinit var accessToken: String

    @BeforeEach
    fun setUp() {
        user = saveUser()
        accessToken = tokenService.issue(user).accessToken
    }

    @AfterEach
    fun tearDown() {
        notificationRepository.deleteAll()
        jdbcTemplate.update("DELETE FROM notification_setting")
        jdbcTemplate.update("DELETE FROM track")
        refreshTokenRepository.deleteAll()
        appUserRepository.deleteAll()
    }

    @Test
    fun `알림이 없으면 빈 목록을 반환한다`() {
        inbox().andExpect {
            status { isOk() }
            content { json("""{"items":[],"next":null}""") }
        }
    }

    @Test
    fun `저장한 알림을 명세와 같은 모양으로 반환한다`() {
        val trackId = insertTrack()
        send(
            NotificationContent.replied(
                spotName = "성수역 3번 출구",
                trackTitle = "seasons",
                trackId = trackId,
                noteReadId = 4410,
            ),
        )
        val saved = notificationRepository.findAll().single()

        assertThat(saved.trackId).isEqualTo(trackId)
        inbox().andExpect {
            status { isOk() }
            content {
                json(
                    """
                    {
                      "items": [
                        {
                          "id": "${saved.id}",
                          "kind": "replied",
                          "title": "답장이 왔어요",
                          "body": "성수역 3번 출구 · seasons",
                          "at": "${saved.createdAt}",
                          "read": false,
                          "track": null,
                          "noteId": "4410",
                          "pinId": null
                        }
                      ],
                      "next": null
                    }
                    """.trimIndent(),
                    JsonCompareMode.STRICT,
                )
            }
        }
    }

    @Test
    fun `최근 30일 알림만 최신순으로 반환한다`() {
        val now = Instant.now()
        saveAt(now.minus(Duration.ofDays(29)))
        saveAt(now.minus(Duration.ofDays(31)))
        saveAt(now)
        val ids = savedNotifications().map { it.id.toString() }

        inbox().andExpect {
            jsonPath("$.items[*].id") { value(contains(ids[2], ids[0])) }
        }
    }

    @Test
    fun `다른 사람의 알림은 보이지 않고 읽음으로 바뀌지도 않는다`() {
        val other = saveUser()
        send(NotificationContent.gifted(30), to = other)
        val id = notificationRepository.findAll().single().id

        inbox().andExpect { jsonPath("$.items") { isEmpty() } }
        read(id).andExpect {
            status { isOk() }
            jsonPath("$.items") { isEmpty() }
        }
        readAll().andExpect { status { isOk() } }

        assertThat(notificationRepository.findAll().single().readAt).isNull()
    }

    @Test
    fun `한 줄을 읽으면 그 줄만 바뀐 전체 목록을 반환한다`() {
        send(NotificationContent.gifted(10))
        send(NotificationContent.gifted(30))
        val (first, second) = savedNotifications()

        read(first.id).andExpect {
            status { isOk() }
            jsonPath("$.items[*].id") { value(contains(second.id.toString(), first.id.toString())) }
            jsonPath("$.items[*].read") { value(contains(false, true)) }
        }
    }

    @Test
    fun `다시 읽어도 처음 읽은 시각이 남는다`() {
        send(NotificationContent.gifted(10))
        val id = notificationRepository.findAll().single().id

        read(id)
        val firstReadAt = notificationRepository.findAll().single().readAt
        read(id)

        assertThat(firstReadAt).isNotNull()
        assertThat(notificationRepository.findAll().single().readAt).isEqualTo(firstReadAt)
    }

    @Test
    fun `모두 읽으면 전체가 읽음으로 바뀐다`() {
        send(NotificationContent.gifted(10))
        send(NotificationContent.gifted(30))

        readAll().andExpect {
            status { isOk() }
            jsonPath("$.items[*].read") { value(contains(true, true)) }
        }
    }

    @Test
    fun `원래 일이 취소되면 알림도 남지 않는다`() {
        transactionTemplate.executeWithoutResult { status ->
            notificationService.notify(userId = user.id, content = NotificationContent.gifted(10))
            status.setRollbackOnly()
        }

        assertThat(notificationRepository.findAll()).isEmpty()
    }

    @Test
    fun `트랜잭션 밖에서 저장하면 거절한다`() {
        assertThatThrownBy {
            notificationService.notify(userId = user.id, content = NotificationContent.gifted(10))
        }.isInstanceOf(IllegalTransactionStateException::class.java)
    }

    @Test
    fun `보호 끝남은 켜 둔 사람에게만 남긴다`() {
        val content =
            NotificationContent.protectionEnded(
                spotName = "서울숲",
                trackTitle = "seasons",
                trackId = insertTrack(),
                pinId = 77,
            )

        send(content)
        assertThat(notificationRepository.findAll()).isEmpty()

        jdbcTemplate.update("INSERT INTO notification_setting (user_id) VALUES (?)", user.id)
        send(content)
        assertThat(notificationRepository.findAll()).isEmpty()

        jdbcTemplate.update("UPDATE notification_setting SET disabled_kinds = '{}' WHERE user_id = ?", user.id)
        send(content)
        inbox().andExpect {
            jsonPath("$.items[0].kind") { value("protectionEnded") }
            jsonPath("$.items[0].pinId") { value("77") }
        }
    }

    @Test
    fun `모든 종류를 저장하고 다시 읽을 수 있다`() {
        NotificationKind.entries.forEach { kind -> saveAt(Instant.now(), kind) }

        assertThat(notificationRepository.findAll().map { it.kind })
            .containsExactlyInAnyOrderElementsOf(NotificationKind.entries)
        assertThat(jdbcTemplate.queryForList("SELECT kind FROM notification", String::class.java))
            .containsExactlyInAnyOrderElementsOf(NotificationKind.entries.map { it.value })
    }

    @Test
    fun `숫자가 아닌 id는 400을 반환한다`() {
        mvc
            .post("/notifications/abc/read") {
                header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken")
            }.andExpect {
                status { isBadRequest() }
                jsonPath("$.code") { value("bad_request") }
            }
    }

    @Test
    fun `토큰이 없으면 401을 반환한다`() {
        mvc.get("/notifications").andExpect { status { isUnauthorized() } }
        mvc.post("/notifications/1/read").andExpect { status { isUnauthorized() } }
        mvc.post("/notifications/read-all").andExpect { status { isUnauthorized() } }
    }

    private fun saveUser(): AppUser =
        appUserRepository.save(
            AppUser(
                role = UserRole.USER,
                authProvider = SocialProvider.KAKAO,
                createdAt = Instant.now(),
            ),
        )

    private fun savedNotifications(): List<Notification> = notificationRepository.findAll().sortedBy { it.id }

    private fun insertTrack(): Long =
        requireNotNull(
            jdbcTemplate.queryForObject(
                "INSERT INTO track (title, artist, created_at) VALUES ('seasons', 'wave to earth', now()) RETURNING id",
                Long::class.java,
            ),
        )

    private fun send(
        content: NotificationContent,
        to: AppUser = user,
    ) {
        transactionTemplate.executeWithoutResult {
            notificationService.notify(userId = to.id, content = content)
        }
    }

    private fun saveAt(
        createdAt: Instant,
        kind: NotificationKind = NotificationKind.GIFTED,
    ) {
        notificationRepository.save(
            Notification(
                userId = user.id,
                kind = kind,
                title = "제목",
                body = "본문",
                trackId = null,
                noteReadId = null,
                pinId = null,
                createdAt = createdAt,
            ),
        )
    }

    private fun inbox(): ResultActionsDsl =
        mvc.get("/notifications") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken")
        }

    private fun read(id: Long): ResultActionsDsl =
        mvc.post("/notifications/$id/read") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken")
        }

    private fun readAll(): ResultActionsDsl =
        mvc.post("/notifications/read-all") {
            header(HttpHeaders.AUTHORIZATION, "Bearer $accessToken")
        }
}
