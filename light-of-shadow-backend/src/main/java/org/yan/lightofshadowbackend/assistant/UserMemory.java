package org.yan.lightofshadowbackend.assistant;

import java.util.List;
import java.util.regex.Pattern;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.yan.lightofshadowbackend.common.ErrorCode;
import org.yan.lightofshadowbackend.exception.ApiException;

@Service
public class UserMemory {
    private final JdbcTemplate db;
    public UserMemory(JdbcTemplate db) { this.db = db; }
    public record Item(String name, String value, String scope) {}
    public List<Item> list(String user) {
        return db.query("SELECT name,content,scope FROM user_memory WHERE user_id=? ORDER BY updated_at DESC,name",
                (r,n) -> new Item(r.getString(1),r.getString(2),r.getString(3)), user);
    }
    public List<String> forAssistant(String user, String domain) {
        return list(user).stream().filter(m -> m.scope().equals("shared") || m.scope().equals(domain))
                .limit(20).map(m -> m.name() + "：" + m.value()).toList();
    }
    public void save(String user, Item item) {
        if (item.name()==null || item.name().isBlank() || item.name().length()>64 ||
                item.value()==null || item.value().isBlank() || item.value().length()>240 ||
                !List.of("shared","home","shop").contains(item.scope()==null ? "" : item.scope()))
            throw new ApiException(ErrorCode.BAD_REQUEST,"记忆名称、内容或适用范围不正确");
        db.update("""
            INSERT INTO user_memory(user_id,name,content,scope) VALUES (?,?,?,?)
            ON DUPLICATE KEY UPDATE content=VALUES(content),updated_at=CURRENT_TIMESTAMP
            """,user,item.name().trim(),item.value().trim(),item.scope());
    }
    public boolean forget(String user, String name) {
        return db.update("DELETE FROM user_memory WHERE user_id=? AND name=?",user,name)>0;
    }
    private static final Pattern SAVE = Pattern.compile("^(?:请)?(?:帮我)?记住[：:，, ]*(.+)$");
    private static final Pattern DELETE = Pattern.compile("^(?:请)?(?:帮我)?忘记[：:，, ]*(.+)$");
    public String command(String user, String text) {
        var del=DELETE.matcher(text.strip());
        if (del.matches()) return forget(user,del.group(1).strip()) ? "已删除这条记忆。" : "没有找到这个名称，请在设置的「我的记忆」中查看。";
        var save=SAVE.matcher(text.strip());
        if (!save.matches()) return null;
        String[] pair=save.group(1).split("[：:]",2);
        String value=pair[pair.length-1].trim();
        String name=pair[0].trim();
        if (name.length()>64 || value.length()>240) return "请用“记住 名称：内容”保存一条简短偏好。";
        save(user,new Item(name,value,"shared"));
        return "已记住：" + value + "。你可以在设置中修改或删除。";
    }
}
