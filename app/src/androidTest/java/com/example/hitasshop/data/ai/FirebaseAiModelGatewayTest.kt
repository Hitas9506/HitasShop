package com.example.hitasshop.data.ai

import com.example.hitasshop.domain.assistant.AssistantPrompt
import com.example.hitasshop.domain.assistant.AssistantTools
import com.example.hitasshop.domain.assistant.ModelMessage
import com.example.hitasshop.domain.assistant.ModelPart
import com.example.hitasshop.domain.assistant.ModelReply
import com.example.hitasshop.domain.assistant.Role
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Test

@Ignore("Requires network, Firebase AI Logic enabled, and App Check")
class FirebaseAiModelGatewayTest {
    @Test
    fun `gemini answers a plain greeting`() = runBlocking {
        val r = FirebaseAiModelGateway().generate(
            AssistantPrompt.SYSTEM,
            listOf(ModelMessage(Role.USER, listOf(ModelPart.Text("Xin chào")))),
            emptyList(),
        )
        assertTrue((r.getOrThrow() as ModelReply.Text).text.isNotBlank())
    }

    @Test
    fun `gemini asks for the search tool when stock is requested`() = runBlocking {
        val r = FirebaseAiModelGateway().generate(
            AssistantPrompt.SYSTEM,
            listOf(ModelMessage(Role.USER, listOf(ModelPart.Text("Dây điện 2.5 còn bao nhiêu?")))),
            AssistantTools.specs,
        )
        assertEquals("search_products", (r.getOrThrow() as ModelReply.Calls).calls.first().name)
    }
}
