# Advanced Human AI Agent — Kotlin + XML + Gemini

यह starter project Android chat UI, Hindi voice input, Android Text-to-Speech, FastAPI backend, Gemini API और Firebase Auth/Firestore chat history का आधार देता है।

## आवश्यकताएँ
- Android Studio और JDK 17
- Python 3.10+
- Gemini API key
- Firebase project

## Firebase सेटअप
1. https://console.firebase.google.com/ पर project बनाएं।
2. Android app package: `com.advancedagent`
3. `google-services.json` डाउनलोड करके `app/` folder में रखें।
4. Authentication में Anonymous sign-in enable करें।
5. Firestore Database बनाएं और root में दी गई `firestore.rules` publish करें।

## Backend सेटअप
`backend/` में terminal खोलें:
```bash
python -m venv .venv
# Windows: .venv\\Scripts\\activate
# macOS/Linux: source .venv/bin/activate
pip install -r requirements.txt
```
Gemini key environment variable में रखें:
```bash
# Windows PowerShell
$env:GEMINI_API_KEY="YOUR_KEY"
# macOS/Linux
export GEMINI_API_KEY="YOUR_KEY"
```
Run:
```bash
uvicorn main:app --host 0.0.0.0 --port 8000 --reload
```
Health: `http://127.0.0.1:8000/health`

## Android सेटअप
1. Android Studio में project खोलें।
2. `app/google-services.json` जोड़ें।
3. App में सबसे ऊपर **Server URL** field में backend address सेट करें (Set बटन दबाएँ, फ़ोन में सेव रहता है):
   - Emulator: `http://10.0.2.2:8000/` (default)
   - Physical phone: PC का LAN IP, जैसे `http://192.168.1.5:8000/` (फ़ोन और PC एक ही Wi-Fi पर)
4. Gradle Sync करें और ऐप Run करें।

## APK
Android Studio > Build > Build Bundle(s) / APK(s) > Build APK(s)।
Signed APK: Build > Generate Signed Bundle / APK।

## Firestore संरचना
`users/{uid}/messages/{messageId}` में role, text, createdAt सेव होते हैं।

## सुरक्षा / उत्पादन
- Gemini key APK में न रखें; backend secret/environment में रखें।
- Backend में Firebase ID token verification, HTTPS, rate limiting, quota, App Check और abuse protection जोड़ें।
- CORS को production में अपने domain तक सीमित करें।
- Voice अभी push-to-talk है, continuous real-time voice नहीं।
- PDF upload, live avatar lip-sync, web search provider और वास्तविक autonomous tool execution अगले development modules हैं।
- संवेदनशील actions (message भेजना, delete, payment) से पहले user confirmation अनिवार्य रखें।

## आधिकारिक दस्तावेज
- Gemini: https://ai.google.dev/gemini-api/docs
- Firebase Android: https://firebase.google.com/docs/android/setup
- Firebase Auth: https://firebase.google.com/docs/auth/android/anonymous-auth
- Firestore: https://firebase.google.com/docs/firestore
- Android SpeechRecognizer: https://developer.android.com/reference/android/speech/SpeechRecognizer
