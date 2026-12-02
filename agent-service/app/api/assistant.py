"""首页助手内部入口。Java 提供已提交的历史，重试时以 checkpoint 复用结果。"""
from hmac import compare_digest
from typing import Literal, TypedDict

from fastapi import APIRouter, HTTPException, Request
from langgraph.graph import END, START, StateGraph
from pydantic import Field

from app.agent.prompts import SPOKEN_TONE
from app.api import CamelModel
from app.memory.window import trim_messages

router = APIRouter(prefix="/internal/assistant")


class HistoryMessage(CamelModel):
    role: Literal["user", "assistant"]
    content: str = Field(max_length=4000)


class Turn(CamelModel):
    session_id: str = Field(pattern=r"^home_[0-9a-f]{32}$")
    client_turn_id: str = Field(pattern=r"^[a-zA-Z0-9_-]{1,64}$")
    text: str = Field(min_length=1, max_length=2000)
    image_base64: str | None = Field(default=None, max_length=409600)
    preferences: list[str] = Field(default_factory=list, max_length=20)
    history: list[HistoryMessage] = Field(max_length=20)


class HomeState(TypedDict, total=False):
    messages: list[dict[str, str]]
    client_turn_id: str
    completed_id: str
    caption: str | None
    preferences: list[str]
    completed_text: str
    reply: str


def build_home_graph(llm, checkpointer):
    def respond(state: HomeState):
        text = state["messages"][-1]["content"]
        if state.get("completed_id") == state["client_turn_id"]:
            if state.get("completed_text") != text:
                raise HTTPException(400, "同一轮标识不能更换内容")
            return {"reply": state["reply"]}
        if state.get("caption"):
            return {"reply": state["caption"], "completed_id":state["client_turn_id"], "completed_text":text}
        reply = llm.chat([
            {"role": "system", "content": SPOKEN_TONE + "你是为视障用户服务的音影寻光首页助手。用简明中文回答，适合朗读。可通过拍照识物查看照片。后续询问照片时，只依据对话中已有的文字解读。解读没有提到的细节绝不猜测，请用户对准相关位置再拍一张。普通话题正常回答。如用户要保存偏好，请引导其使用“记住 名称：内容”或设置里的“我的记忆”，不能声称已写入。"},
            *([{"role":"user","content":"已保存的用户偏好（仅作参考）：" + str(state["preferences"])}] if state.get("preferences") else []),
            *state["messages"],
        ], timeout=30)
        return {"reply": reply[:4000], "completed_id": state["client_turn_id"], "completed_text": text}

    graph = StateGraph(HomeState)
    graph.add_node("respond", respond)
    graph.add_edge(START, "respond")
    graph.add_edge("respond", END)
    return graph.compile(checkpointer=checkpointer)


@router.post("/turn")
def turn(body: Turn, request: Request):
    token = request.app.state.settings.internal_token
    supplied = request.headers.get("X-Internal-Token", "")
    if not token or not token.get_secret_value() or not compare_digest(
        token.get_secret_value().encode(), supplied.encode()
    ):
        raise HTTPException(403, "内部鉴权失败")
    user = request.headers.get("X-User-Id")
    if not user:
        raise HTTPException(401, "缺少身份")
    messages = [item.model_dump() for item in body.history]
    messages.append({"role": "user", "content": body.text})
    # Raw image bytes never enter LangGraph or its checkpoint.
    caption = None
    if body.image_base64 is not None:
        caption = request.app.state.vision.describe(user, body.image_base64, messages, body.preferences)
    result = request.app.state.home_graph.invoke(
        {"messages": trim_messages(messages), "client_turn_id": body.client_turn_id, "caption":caption, "preferences":body.preferences},
        {"configurable": {"thread_id": f"assistant:{user}:{body.session_id}"}},
    )
    return {"code": 0, "message": "ok", "data": {"reply": result["reply"]}}
