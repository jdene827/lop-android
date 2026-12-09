package com.lop.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.lop.app.navigation.LopNavGraph
import com.lop.app.ui.theme.LopTheme

class MainActivity : ComponentActivity() {

    /** https://lop.app/r/CODE 초대 링크로 들어온 경우의 코드 */
    private var inviteCode: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        inviteCode = extractInviteCode(intent)

        setContent {
            LopTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    LopNavGraph(initialInviteCode = inviteCode)
                }
            }
        }
    }

    private fun extractInviteCode(intent: Intent?): String? {
        val data = intent?.data ?: return null
        if (data.host != "lop.app") return null
        val segments = data.pathSegments
        return segments.takeIf { it.size >= 2 && it[0] == "r" }?.get(1)?.uppercase()
    }
}
