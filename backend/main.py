import os
from fastapi import FastAPI, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field
from google import genai
from google.genai import types

app = FastAPI(title="Advanced Human AI Agent API", version="1.0.0")
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],  # Restrict this in production.
    allow_credentials=False,
    allow_methods=["GET", "POST"],
    allow_headers=["Content-Type", "Authorization"],
)

class ChatRequest(BaseModel):
    message: str = Field(min_length=1, max_length=12000)
    language: str = "auto"

class ChatResponse(BaseModel):
    reply: str

SYSTEM_INSTRUCTION = (
    "You are a helpful, honest and safe human-style AI assistant. "
    "Reply in the user's language, preferably Hindi when the user writes Hindi. "
    "Never claim an action was completed unless a connected tool actually did it. "
    "Ask confirmation before sensitive or irreversible actions. "
    "For coding requests, provide testable steps and state assumptions."
)

@app.get("/health")
def health():
    return {"status": "ok", "service": "advanced-human-ai-agent"}

@app.post("/chat", response_model=ChatResponse)
def chat(request: ChatRequest):
    key = os.getenv("GEMINI_API_KEY")
    if not key:
        raise HTTPException(status_code=500, detail="GEMINI_API_KEY is not configured")
    try:
        client = genai.Client(api_key=key)
        model = os.getenv("GEMINI_MODEL", "gemini-2.5-flash")
        result = client.models.generate_content(
            model=model,
            contents=request.message,
            config=types.GenerateContentConfig(
                system_instruction=SYSTEM_INSTRUCTION,
                temperature=0.7,
                max_output_tokens=2048,
            ),
        )
        return ChatResponse(reply=result.text or "मुझे स्पष्ट जवाब नहीं मिला।")
    except Exception as exc:
        print(f"Gemini error: {type(exc).__name__}: {exc}")
        raise HTTPException(
            status_code=502,
            detail="Gemini से जवाब नहीं मिला। API key, quota और model configuration जांचें।"
        )
