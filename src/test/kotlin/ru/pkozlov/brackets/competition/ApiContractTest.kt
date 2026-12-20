package ru.pkozlov.brackets.competition

import io.ktor.client.call.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.testing.*
import ru.pkozlov.brackets.app.plugins.ApiError
import ru.pkozlov.brackets.participant.dto.ParticipantDto
import java.util.UUID
import kotlin.test.*

class ApiContractTest {
    private val url = "/competitions/eff81db2-e3f5-47eb-bdd8-827ed5dfb322"

    private suspend fun HttpResponse.assertError(expected: HttpStatusCode) {
        assertEquals(expected, status)
        val error = body<ApiError>()
        assertEquals(expected.value, error.status)
        assertTrue(error.message.isNotBlank())
    }

    @Test
    fun `errors have a common JSON body`() = testApplication {
        initPlugins()
        val client = initClient()
        client.get("/competitions/x").assertError(HttpStatusCode.BadRequest)
        client.get("$url/grids?gender=invalid").assertError(HttpStatusCode.BadRequest)
        client.post("$url/grids") {
            contentType(ContentType.Application.Json)
            setBody("{")
        }.assertError(HttpStatusCode.BadRequest)
        client.get("/competitions/${UUID.randomUUID()}").assertError(HttpStatusCode.NotFound)
        client.post("$url/complete").assertError(HttpStatusCode.Conflict)
        client.post("$url/grids/single") {
            contentType(ContentType.Application.Json)
            setBody("""{"gender":"MALE","ageCategory":"2012-2011","weightCategory":"52"}""")
        }.assertError(HttpStatusCode.UnprocessableEntity)
    }

    @Test
    fun `empty collections are JSON and missing grids are not empty successes`() = testApplication {
        initPlugins()
        val client = initClient()
        assertEquals("[]", client.get("$url/grids").bodyAsText())
        val grid = UUID.randomUUID()
        client.patch("$url/grids/$grid/nodes/swap") {
            contentType(ContentType.Application.Json)
            setBody("""{"firstNodeId":"${UUID.randomUUID()}","secondNodeId":"${UUID.randomUUID()}"}""")
        }.assertError(HttpStatusCode.NotFound)
    }

    @Test
    fun `participant creation and deletion return distinct statuses`() = testApplication {
        initPlugins()
        val client = initClient()
        val response = client.post("$url/participants") {
            contentType(ContentType.Application.Json)
            setBody("""{"firstName":"John","lastName":"Doe","middleName":"","birthDate":"2012-01-01",
                "gender":"MALE","ageCategory":"2012-2011","weightCategory":"52","rank":"",
                "settlement":"","coachFullName":"","team":"Club"}""")
        }
        assertEquals(HttpStatusCode.Created, response.status)
        val path = "$url/participants/${response.body<ParticipantDto>().id}"
        val deleted = client.delete(path)
        assertEquals(HttpStatusCode.NoContent, deleted.status)
        assertEquals("", deleted.bodyAsText())
        client.delete(path).assertError(HttpStatusCode.NotFound)
    }
}
