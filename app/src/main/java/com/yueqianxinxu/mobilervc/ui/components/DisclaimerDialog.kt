package com.yueqianxinxu.mobilervc.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yueqianxinxu.mobilervc.domain.DISCLAIMER_TEXT
import com.yueqianxinxu.mobilervc.domain.DisclaimerScrollPolicy
import com.yueqianxinxu.mobilervc.ui.theme.Mint
import com.yueqianxinxu.mobilervc.ui.theme.StudioBlack
import com.yueqianxinxu.mobilervc.ui.theme.TextFaint
import com.yueqianxinxu.mobilervc.ui.theme.TextPrimary
import com.yueqianxinxu.mobilervc.ui.theme.TextSecondary

/**
 * Mandatory first-launch legal gate.
 *
 * Back press and outside taps are disabled. The consent checkbox only unlocks
 * after the user has actually scrolled to the end of the agreement, and the
 * accept button only unlocks after the checkbox is ticked.
 */
@Composable
fun DisclaimerDialog(onAccept: () -> Unit) {
    val scrollState = rememberScrollState()
    var viewportHeight by remember { mutableIntStateOf(0) }
    var contentHeight by remember { mutableIntStateOf(0) }
    var checked by remember { mutableStateOf(false) }

    val needsScroll = contentHeight > viewportHeight
    val canAgree = DisclaimerScrollPolicy.canAgree(
        needsScroll = needsScroll,
        scrollValue = scrollState.value,
        scrollMax = scrollState.maxValue,
        checked = checked,
    )
    val canCheck = !needsScroll || scrollState.value >= scrollState.maxValue - 8

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(StudioBlack)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 18.dp),
        ) {
            Text(
                text = "用户协议与免责声明",
                color = TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "请完整阅读至底部，勾选同意后方可使用",
                color = TextFaint,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .onSizeChanged { viewportHeight = it.height },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .onSizeChanged { contentHeight = it.height },
                ) {
                    Text(
                        text = DISCLAIMER_TEXT,
                        color = TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 20.sp,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = { if (canCheck) checked = it },
                    enabled = canCheck,
                    colors = CheckboxDefaults.colors(
                        checkedColor = Mint,
                        uncheckedColor = TextFaint,
                        checkmarkColor = StudioBlack,
                    ),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (canCheck) {
                        "我已阅读并同意全部条款"
                    } else {
                        "请滑动阅读至底部后再勾选"
                    },
                    color = if (canCheck) TextSecondary else TextFaint,
                    fontSize = 12.sp,
                )
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onAccept,
                enabled = canAgree,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Mint,
                    contentColor = StudioBlack,
                    disabledContainerColor = Mint.copy(alpha = 0.25f),
                    disabledContentColor = StudioBlack.copy(alpha = 0.5f),
                ),
            ) {
                Text(
                    text = "同意并继续",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = "如不同意，请退出并卸载本软件。",
                color = TextFaint,
                fontSize = 10.sp,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}