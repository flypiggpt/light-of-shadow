package org.yan.lightofshadowbackend.assistant;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.yan.lightofshadowbackend.common.ErrorCode;
import org.yan.lightofshadowbackend.exception.ApiException;
import org.yan.lightofshadowbackend.shoppingguide.client.AgentGatewayClient;

@Service
public class HomeAssistantService {
    private final JdbcTemplate db;
    private final AgentGatewayClient agent;
    private final UserMemory memory;

    public HomeAssistantService(JdbcTemplate db, AgentGatewayClient agent, UserMemory memory) {
        this.memory = memory;
        this.db = db;
        this.agent = agent;
    }

    public record Turn(long id, String clientTurnId, String text, String reply, String sceneId) {}
    public record Page(List<Turn> turns, Long nextBefore) {}

    @Transactional
    public String session(String user, boolean createNew) {
        db.queryForObject("SELECT id FROM sys_user WHERE id=? FOR UPDATE", String.class, user);
        if (!createNew) {
            var ids = db.queryForList("SELECT session_id FROM assistant_session WHERE user_id=? ORDER BY seq DESC LIMIT 1",
                    String.class, user);
            if (!ids.isEmpty()) return ids.getFirst();
        }
        String id = "home_" + UUID.randomUUID().toString().replace("-", "");
        db.update("INSERT INTO assistant_session(session_id,user_id) VALUES (?,?)", id, user);
        return id;
    }

    private void requireOwner(String user, String id, boolean lock) {
        var rows = db.queryForList("SELECT seq FROM assistant_session WHERE user_id=? AND session_id=?"
                + (lock ? " FOR UPDATE" : ""), Long.class, user, id);
        if (rows.isEmpty()) throw new ApiException(ErrorCode.NOT_FOUND, "会话不存在");
    }

    private List<Turn> recent(String id, long before, int limit) {
        return db.query("""
                SELECT id,client_turn_id,user_text,reply,scene_id FROM assistant_turn
                WHERE session_id=? AND id<? ORDER BY id DESC LIMIT ?
                """, (rs, n) -> new Turn(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5)),
                id, before, limit);
    }

    public Page messages(String user, String id, long before, int size) {
        if (size < 1 || size > 50 || before < 1) throw new ApiException(ErrorCode.BAD_REQUEST, "无效分页参数");
        requireOwner(user, id, false);
        List<Turn> turns = recent(id, before, size + 1);
        boolean more = turns.size() > size;
        if (more) turns.removeLast();
        Collections.reverse(turns);
        return new Page(turns, more ? turns.getFirst().id() : null);
    }

    @Transactional
    public String turn(String user, String id, String key, String text) {
        return send(user,id,key,text,null,null).reply();
    }

    public record Result(String clientTurnId, String reply, String sceneId) {}

    @Transactional
    public Result send(String user, String id, String key, String text, String image, String reference) {
        if (key == null || !key.matches("[A-Za-z0-9_-]{1,64}") || text == null || text.isBlank() || text.length() > 2000)
            throw new ApiException(ErrorCode.BAD_REQUEST, "无效的文本或轮次标识");
        requireOwner(user, id, true);
        if (image != null && reference != null)
            throw new ApiException(ErrorCode.BAD_REQUEST,"拍新照片和追问旧照片只能选一项");
        if (image != null) SceneImage.validate(image);
        if (reference != null && !reference.matches("[a-zA-Z0-9_-]{1,64}"))
            throw new ApiException(ErrorCode.BAD_REQUEST,"照片编号无效");
        String scene = null; // Legacy nullable response field; images have no retrieval handle.
        String hash = org.springframework.util.DigestUtils.md5DigestAsHex(
                (text + "\u0000" + reference + "\u0000" + image).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var previous = db.query("SELECT request_hash,reply FROM assistant_turn WHERE session_id=? AND client_turn_id=?",
                (rs, n) -> new String[]{rs.getString(1), rs.getString(2)}, id, key);
        if (!previous.isEmpty()) {
            if (!previous.getFirst()[0].equals(hash)) throw new ApiException(ErrorCode.BAD_REQUEST, "同一轮标识不能更换内容");
            return new Result(key,previous.getFirst()[1],scene);
        }
        var history = new ArrayList<Map<String, String>>();
        for (Turn t : recent(id, Long.MAX_VALUE, 10).reversed()) {
            history.add(Map.of("role", "user", "content", t.text()));
            history.add(Map.of("role", "assistant", "content", t.reply()));
        }
        String reply = image == null ? memory.command(user,text) : null;
        if (reply == null) {
            var payload = new java.util.HashMap<String,Object>(Map.of("sessionId",id,"clientTurnId",key,
                    "text",text,"history",history,"preferences",memory.forAssistant(user,"home")));
            if (image != null) payload.put("imageBase64",image);

            reply = agent.homeTurn(user,payload);
        }
        db.update("INSERT INTO assistant_turn(session_id,client_turn_id,user_text,reply,scene_id,request_hash) VALUES (?,?,?,?,?,?)",
                id,key,text,reply,scene,hash);
        return new Result(key,reply,scene);
    }
}
