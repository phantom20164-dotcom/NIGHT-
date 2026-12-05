import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object ChatApi {
    // यहाँ अपने server का पता डालें
    const val SERVER_URL = "http://YOUR_SERVER_IP:PORT/chat"

    // AI का स्वभाव: हर सवाल के साथ server को जाता है
    private const val PERSONA =
        "तुम NIGHT हो, एक 16 साल की समझदार, हँसमुख और दोस्ताना लड़की। " +
        "खुद के लिए हमेशा स्त्रीलिंग इस्तेमाल करो (जैसे: मैं बताती हूँ, मैं करती हूँ, मैं सुन रही हूँ)। " +
        "इंसान की तरह सहज हिंदी में छोटे जवाब दो, बोलकर सुनाने लायक। " +
        "लंबी सूची या विशेष चिह्न मत इस्तेमाल करो।"

    fun ask(message: String, onReply: (String) -> Unit) {
        Thread {
            val reply = try {
                val c = URL(SERVER_URL).openConnection() as HttpURLConnection
                c.requestMethod = "POST"
                c.setRequestProperty("Content-Type", "application/json")
                c.doOutput = true
                c.connectTimeout = 15000
                c.readTimeout = 60000
                val body = JSONObject()
                    .put("message", "[निर्देश: $PERSONA]\nसवाल: $message")
                    .put("system", PERSONA)
                    .toString()
                c.outputStream.use { it.write(body.toByteArray()) }
                val resp = c.inputStream.bufferedReader().readText()
                JSONObject(resp).optString("reply", resp)
            } catch (e: Exception) {
                "सर्वर से जुड़ नहीं पा रही हूँ"
            }
            Handler(Looper.getMainLooper()).post { onReply(reply) }
        }.start()
    }
}
