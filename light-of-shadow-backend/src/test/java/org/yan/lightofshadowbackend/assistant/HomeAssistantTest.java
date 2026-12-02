package org.yan.lightofshadowbackend.assistant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.yan.lightofshadowbackend.exception.ApiException;
import org.yan.lightofshadowbackend.shoppingguide.client.AgentGatewayClient;

@SpringBootTest
@Transactional
class HomeAssistantTest {
    @Autowired HomeAssistantService service;
    @Autowired JdbcTemplate db;
    @MockBean AgentGatewayClient agent;

    @Test
    void restoresCurrentSessionAndPaginatesOnlyOwnedTurns() {
        String user = "home_test";
        db.update("INSERT INTO sys_user(id,username,email,password_hash,nickname) VALUES(?,?,?,?,?)",
                user, user, "home@example.com", "unused", "测试");
        String id = service.session(user, false);
        assertEquals(id, service.session(user, false));
        when(agent.homeTurn(eq(user), anyMap())).thenReturn("好");
        service.turn(user, id, "one", "你好");
        service.turn(user, id, "one", "你好");
        assertThrows(ApiException.class, () -> service.turn(user, id, "one", "更改"));
        service.turn(user, id, "two", "再见");
        verify(agent, times(2)).homeTurn(eq(user), anyMap());
        var latest = service.messages(user, id, Long.MAX_VALUE, 1);
        assertEquals("two", latest.turns().getFirst().clientTurnId());
        assertEquals("one", service.messages(user, id, latest.nextBefore(), 1).turns().getFirst().clientTurnId());
        assertThrows(ApiException.class, () -> service.messages("other", id, Long.MAX_VALUE, 20));
        assertThrows(ApiException.class, () -> service.turn("other", id, "x", "你好"));
        String next = service.session(user, true);
        assertNotEquals(id, next);
        assertEquals(next, service.session(user, false));
        assertTrue(service.messages(user, next, Long.MAX_VALUE, 20).turns().isEmpty());
    }

    @Autowired UserMemory memory;

    @Test
    void explicitMemoriesAreScopedEditableAndRemovable() {
        memory.save("alpha",new UserMemory.Item("口播","先读文字","home"));
        assertTrue(memory.forAssistant("alpha","shop").isEmpty());
        memory.command("alpha","记住 口播：先读招牌");
        assertTrue(memory.forAssistant("alpha","shop").isEmpty());
        assertTrue(memory.forAssistant("alpha","home").contains("口播：先读招牌"));
        assertTrue(memory.forAssistant("beta","home").isEmpty());
        memory.command("alpha","记住 饮料：无糖");
        assertTrue(memory.forAssistant("alpha","shop").contains("饮料：无糖"));
        memory.save("alpha",new UserMemory.Item("饮料","常温","shared"));
        assertFalse(memory.forAssistant("alpha","home").contains("饮料：无糖"));
        memory.command("alpha","忘记 饮料");
        assertTrue(memory.forAssistant("alpha","shop").isEmpty());
    }
}
