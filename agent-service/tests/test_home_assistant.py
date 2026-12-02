from types import SimpleNamespace
from unittest.mock import Mock

from fastapi import FastAPI
from fastapi.testclient import TestClient
from langgraph.checkpoint.memory import InMemorySaver
from pydantic import SecretStr

from app.api.assistant import build_home_graph, router


def test_checkpoint_retries_and_session_isolation():
    llm = Mock()
    llm.chat.side_effect = ["第一条回复", "新会话回复", "续聊回复"]
    app = FastAPI()
    app.include_router(router)
    app.state.settings = SimpleNamespace(internal_token=SecretStr("local-test-secret"))
    app.state.home_graph = build_home_graph(llm, InMemorySaver())
    client = TestClient(app)
    path = "/internal/assistant/turn"
    headers = {"X-Internal-Token": "local-test-secret", "X-User-Id": "alice"}
    body = {"sessionId": "home_" + "a"*32, "clientTurnId": "one", "text": "第一条", "history": []}
    assert client.post(path, json=body).status_code == 403
    for _ in range(2):
        assert client.post(path, headers=headers, json=body).json()["data"]["reply"] == "第一条回复"
    assert llm.chat.call_count == 1
    assert client.post(path, headers=headers, json={**body, "text": "不同内容"}).status_code == 400
    assert client.post(path, headers=headers, json={**body, "sessionId": "home_"+"b"*32}).json()["data"]["reply"] == "新会话回复"
    # Simulate checkpoint loss. The Java message window still supplies prior turns.
    app.state.home_graph = build_home_graph(llm, InMemorySaver())
    history = [{"role": "user", "content": "第一条"}, {"role": "assistant", "content": "第一条回复"}]
    response = client.post(path, headers=headers, json={**body, "clientTurnId": "two", "text": "继续", "history": history})
    assert response.status_code == 200
    assert llm.chat.call_args.args[0][1:] == [*history, {"role": "user", "content": "继续"}]


def test_photo_turn_and_plain_chat_do_not_reuse_stale_scene():
    llm = Mock()
    llm.chat.return_value = "没有提到文字，请再拍一下标牌。"
    graph = build_home_graph(llm, InMemorySaver())
    config = {"configurable": {"thread_id": "home:test"}}
    msg = [{"role": "user", "content": "是什么"}]
    result = graph.invoke({"client_turn_id": "picture", "messages": msg, "caption": "蓝色圆形"}, config)
    assert result["reply"] == "蓝色圆形"
    history = [*msg, {"role":"assistant","content":result["reply"]}, {"role":"user","content":"上面写了什么？"}]
    graph.invoke({"client_turn_id":"follow", "messages":history, "caption":None}, config)
    assert llm.chat.call_args.args[0][1:] == history
