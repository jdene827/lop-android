package com.lop.app.navigation

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.lop.app.MainViewModel
import com.lop.app.ui.screens.CreateRoomScreen
import com.lop.app.ui.screens.HomeScreen
import com.lop.app.ui.screens.RoomScreen
import com.lop.app.ui.screens.SettlementScreen
import com.lop.app.ui.theme.Bg
import com.lop.app.util.ShareInviteHelper

object Routes {
    const val HOME = "home"
    const val CREATE = "create"
    const val ROOM = "room"
    const val SETTLEMENT = "settlement"

    fun room(id: String) = "$ROOM/$id"
    fun settlement(id: String) = "$SETTLEMENT/$id"
}

@Composable
fun LopNavGraph(
    initialInviteCode: String? = null,
    navController: NavHostController = rememberNavController(),
    viewModel: MainViewModel = viewModel()
) {
    val rooms by viewModel.rooms.collectAsStateWithLifecycle()
    val nickname by viewModel.nickname.collectAsStateWithLifecycle()
    val clockOffset by viewModel.clockOffsetMillis.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val now = System.currentTimeMillis() + clockOffset

    fun openRoom(room: com.lop.app.data.model.Room) {
        navController.navigate(
            if (room.settled) Routes.settlement(room.id) else Routes.room(room.id)
        )
    }

    // 초대 링크(https://lop.app/r/CODE)로 들어온 경우
    LaunchedEffect(initialInviteCode) {
        if (!initialInviteCode.isNullOrBlank()) {
            viewModel.joinByCode(initialInviteCode) { room ->
                if (room != null) openRoom(room) else {
                    Toast.makeText(context, "초대 코드 $initialInviteCode 인 약속방을 찾을 수 없어요", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    NavHost(navController = navController, startDestination = Routes.HOME) {

        composable(Routes.HOME) {
            HomeScreen(
                rooms = rooms,
                nickname = nickname,
                nowMillis = now,
                clockOffsetMillis = clockOffset,
                onCreate = { navController.navigate(Routes.CREATE) },
                onOpenRoom = { openRoom(it) },
                onJoin = { code, onResult -> viewModel.joinByCode(code, onResult) },
                onRename = viewModel::renameMe
            )
        }

        composable(Routes.CREATE) {
            CreateRoomScreen(
                onBack = { navController.popBackStack() },
                onCreate = { input ->
                    viewModel.createRoom(input) { room ->
                        navController.popBackStack(Routes.HOME, inclusive = false)
                        navController.navigate(Routes.room(room.id))
                    }
                }
            )
        }

        composable(
            route = "${Routes.ROOM}/{roomId}",
            arguments = listOf(navArgument("roomId") { type = NavType.StringType })
        ) { entry ->
            val roomId = entry.arguments?.getString("roomId").orEmpty()
            val room = rooms.firstOrNull { it.id == roomId }
            if (room == null) {
                MissingRoom(
                    loading = rooms.isEmpty(),
                    onBack = { navController.popBackStack() },
                    onHome = { navController.popBackStack(Routes.HOME, inclusive = false) }
                )
            } else {
                RoomScreen(
                    room = room,
                    nowMillis = now,
                    clockOffsetMillis = clockOffset,
                    isDemo = viewModel.isDemo,
                    onBack = { navController.popBackStack() },
                    onCheckIn = { distance -> viewModel.checkIn(room.id, distance) },
                    onSettle = {
                        viewModel.settle(room.id) {
                            navController.navigate(Routes.settlement(room.id))
                        }
                    },
                    onAdvance = { minutes -> viewModel.advanceDemoTime(minutes) },
                    onCopyInvite = {
                        clipboard.setText(AnnotatedString(room.inviteLink()))
                        Toast.makeText(context, "초대 링크를 복사했어요", Toast.LENGTH_SHORT).show()
                    },
                    onShareInvite = {
                        // 기본: Android 시스템 공유 시트(카톡·인스타 DM·문자 등 선택)
                        ShareInviteHelper.shareInvite(context, room)
                    },
                    onKakaoInvite = {
                        // 카카오 디벨로퍼스 앱 키가 있으면 카톡 초대 카드, 없으면 시스템 공유로 폴백
                        if (!ShareInviteHelper.shareViaKakaoSdk(context, room)) {
                            ShareInviteHelper.shareInvite(context, room)
                        }
                    },
                    onAgree = { viewModel.agree(room.id) },
                    onSimulateFriendsAgree = { viewModel.simulateFriendsAgree(room) },
                    onShareMyLocation = { lat, lng -> viewModel.shareMyLocation(room.id, lat, lng) },
                    onUpdatePenalty = { penalty -> viewModel.updatePenalty(room.id, penalty) },
                    onOpenSettlement = { navController.navigate(Routes.settlement(room.id)) }
                )
            }
        }

        composable(
            route = "${Routes.SETTLEMENT}/{roomId}",
            arguments = listOf(navArgument("roomId") { type = NavType.StringType })
        ) { entry ->
            val roomId = entry.arguments?.getString("roomId").orEmpty()
            val room = rooms.firstOrNull { it.id == roomId }
            if (room == null) {
                MissingRoom(
                    loading = rooms.isEmpty(),
                    onBack = { navController.popBackStack() },
                    onHome = { navController.popBackStack(Routes.HOME, inclusive = false) }
                )
            } else {
                SettlementScreen(
                    room = room,
                    nowMillis = now,
                    onBack = { navController.popBackStack() },
                    onHome = { navController.popBackStack(Routes.HOME, inclusive = false) },
                    onNew = {
                        navController.popBackStack(Routes.HOME, inclusive = false)
                        navController.navigate(Routes.CREATE)
                    },
                    onDraw = { draw -> viewModel.applyDraw(room.id, draw) },
                    onUpdatePenalty = { penalty -> viewModel.updatePenaltyLive(room.id, penalty) }
                )
            }
        }
    }
}

@Composable
private fun MissingRoom(loading: Boolean, onBack: () -> Unit, onHome: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Bg), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (loading) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                Text("약속방을 불러오는 중…", color = Color.Gray)
            } else {
                Text("약속방을 찾을 수 없어요.", color = Color.Gray)
                Button(onClick = onHome) { Text("홈으로") }
            }
        }
    }
}
