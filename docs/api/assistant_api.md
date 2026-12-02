# 首页对话、识图与记忆 API

客户端向 Java 提交 Bearer access token，响应为 {code,message,data}。首页与导盲共用会话，商城使用已有导购接口。支持文字、JPEG 抓拍和基于文字解读的后续对话。

| 方法与路径 | 请求和响应 data |
|---|---|
| GET /api/assistant/sessions/current | 获取当前会话，首次自动创建，返回 {sessionId} |
| POST /api/assistant/sessions | 新建并设为当前，返回 {sessionId} |
| POST /api/assistant/sessions/{id}/turns | {clientTurnId,text}，返回 {clientTurnId,reply}。ID 为 1–64 位字母数字、下划线或连字符；文本 1–2000 字符。相同 ID 和文本重试返回已生成回复，更换文本须使用新 ID |
| GET /api/assistant/sessions/{id}/messages | 可选 before（上一页 nextBefore）、size（1–50，默认 20 轮）。返回 {turns,nextBefore}。每轮含 id、clientTurnId、text、reply。每页从早到晚排序，首次返回最新一页，nextBefore 为 null 表示已到开头 |

未登录 401；会话不存在或不属于用户 404；参数无效 400；Agent 不可达 503。失败可用原 clientTurnId 重试。旧会话仍归原用户。历史仅包含完整轮次。

部署时先应用 docs/db/mysql_assistant.sql。Java 和 Agent 均设置相同的 AGENT_INTERNAL_TOKEN，通过 X-Internal-Token 校验内部 POST /internal/assistant/turn。Java 根据 JWT 设置 X-User-Id，发送 sessionId、clientTurnId、text 和最近最多十轮历史。Agent 使用独立的首页 checkpoint，不调用商城工具。

## 照片与追问

turns 请求可携带 imageBase64（无前缀 JPEG，解码后最多 300 KiB）。客户端从内存发送照片，Agent 当次调用视觉模型；历史和 checkpoint 仅保留文字。下一轮直接发送问题，解读不足时提示重拍。每个账号每分钟最多十次视觉调用。

首页使用 DeepSeek V4.1 Flash（API ID 为 deepseek-flash）。识图默认复用服务端 AGENT_LLM_BASE_URL 和 AGENT_LLM_API_KEY；可选 AGENT_VISION_BASE_URL、AGENT_VISION_MODEL、AGENT_VISION_API_KEY 单独指定兼容接口。更换服务地址时须另配视觉密钥。

## 我的记忆

| 方法 | 契约 |
|---|---|
| GET /api/me/memories | 返回 {items:[{name,value,scope}]} |
| PUT /api/me/memories | 提交 {name,value,scope}。同名更新，名称最多 64 字符，内容最多 240 字符，scope 为 shared、shop 或 home |
| DELETE /api/me/memories?name=… | 按当前用户和名称删除，返回 {deleted} |

首页或商城可说“记住 饮品偏好：无糖乌龙茶”或“忘记 饮品偏好”。普通要求只在当前对话中使用。进入聊天时服务端按账号和范围取最多 20 条最近更新的显式偏好。历史消息与照片不跨会话复制。Android 设置中的“我的记忆”可添加、查看、编辑和删除条目。新建默认共享，更新同名条目保留原范围。
