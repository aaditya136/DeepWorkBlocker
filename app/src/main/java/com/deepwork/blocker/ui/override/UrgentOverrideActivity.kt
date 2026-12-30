package com.deepwork.blocker.ui.override

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.deepwork.blocker.DeepWorkApplication
import com.deepwork.blocker.data.db.AccountabilityEventEntity
import com.deepwork.blocker.data.db.AccountabilityEventType
import com.deepwork.blocker.data.prefs.FocusPreferences
import com.deepwork.blocker.domain.ProofValidator
import com.deepwork.blocker.ui.theme.DangerContainer
import com.deepwork.blocker.ui.theme.DangerRed
import com.deepwork.blocker.ui.theme.DeepWorkTheme
import com.deepwork.blocker.ui.theme.GoldAccent
import com.deepwork.blocker.ui.theme.GoldContainer
import com.deepwork.blocker.ui.theme.GoldSoft
import com.deepwork.blocker.ui.theme.Slate700
import com.deepwork.blocker.ui.theme.Slate800
import com.deepwork.blocker.ui.theme.Slate950
import com.deepwork.blocker.ui.theme.SuccessContainer
import com.deepwork.blocker.ui.theme.SuccessEmerald
import com.deepwork.blocker.ui.theme.TextMuted
import com.deepwork.blocker.ui.theme.TextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class UrgentOverrideActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val targetId = intent.getStringExtra(EXTRA_TARGET_ID)
            ?: FocusPreferences.TARGET_SETTINGS_LOCK
        val targetLabel = intent.getStringExtra(EXTRA_TARGET_LABEL)
            ?: "Restricted App"

        setContent {
            DeepWorkTheme {
                UrgentOverrideScreen(
                    targetId = targetId,
                    targetLabel = targetLabel,
                    onCancel = { finish() },
                    onApproved = { category, explanation, proofImagePath, proofRef ->
                        grantTemporaryPassAndLog(
                            targetId = targetId,
                            targetLabel = targetLabel,
                            category = category,
                            explanation = explanation,
                            proofImagePath = proofImagePath,
                            proofRef = proofRef
                        )
                    }
                )
            }
        }
    }

    private fun grantTemporaryPassAndLog(
        targetId: String,
        targetLabel: String,
        category: String,
        explanation: String,
        proofImagePath: String?,
        proofRef: String?
    ) {
        val app = application as DeepWorkApplication
        val isSettingsOverride = targetId == FocusPreferences.TARGET_SETTINGS_LOCK
        val expiresAt = if (isSettingsOverride) {
            app.preferences.grantSettingsOverridePass()
        } else {
            app.preferences.grantEmergencyPass(targetId)
        }

        val eventType = if (isSettingsOverride) {
            AccountabilityEventType.SETTINGS_UNLOCK_OVERRIDE
        } else {
            AccountabilityEventType.URGENT_UNLOCK
        }

        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
            app.database.accountabilityDao().insert(
                AccountabilityEventEntity(
                    eventType = eventType,
                    targetId = targetId,
                    targetLabel = targetLabel,
                    category = category,
                    explanation = explanation.trim(),
                    proofImagePath = proofImagePath,
                    proofReference = proofRef?.trim()?.ifBlank { null },
                    passExpiresAt = expiresAt
                )
            )
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    this@UrgentOverrideActivity,
                    "10-minute temporary emergency pass granted for $targetLabel. Auto-locks after 10 min.",
                    Toast.LENGTH_LONG
                ).show()
                finish()
            }
        }
    }

    companion object {
        private const val EXTRA_TARGET_ID = "extra_target_id"
        private const val EXTRA_TARGET_LABEL = "extra_target_label"

        fun createIntent(
            context: Context,
            targetId: String,
            targetLabel: String
        ): Intent {
            return Intent(context, UrgentOverrideActivity::class.java).apply {
                putExtra(EXTRA_TARGET_ID, targetId)
                putExtra(EXTRA_TARGET_LABEL, targetLabel)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UrgentOverrideScreen(
    targetId: String,
    targetLabel: String,
    onCancel: () -> Unit,
    onApproved: (category: String, explanation: String, proofImagePath: String?, proofReference: String?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedCategory by remember { mutableStateOf(ProofValidator.REASON_CATEGORIES.first()) }
    var explanation by remember { mutableStateOf("") }
    var proofReference by remember { mutableStateOf("") }
    var savedProofImagePath by remember { mutableStateOf<String?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var cooldownSeconds by remember { mutableIntStateOf(ProofValidator.MANDATORY_COOLDOWN_SECONDS) }

    // Mandatory 30-second anti-impulse cooldown timer
    LaunchedEffect(Unit) {
        while (cooldownSeconds > 0) {
            delay(1_000L)
            cooldownSeconds -= 1
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val copied = copyUriToProofFile(context, uri)
                withContext(Dispatchers.Main) {
                    if (copied != null) {
                        savedProofImagePath = copied.absolutePath
                    } else {
                        Toast.makeText(context, "Could not read selected image.", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val file = pendingCameraFile
        if (success && file != null && file.exists() && file.length() > 1024L) {
            savedProofImagePath = file.absolutePath
        }
    }

    val validation = remember(selectedCategory, explanation, savedProofImagePath, proofReference) {
        ProofValidator.validate(
            category = selectedCategory,
            explanation = explanation,
            proofImagePath = savedProofImagePath,
            proofReference = proofReference
        )
    }

    val previewBitmap = remember(savedProofImagePath) {
        savedProofImagePath?.let { path ->
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
            }.getOrNull()
        }
    }

    val canSubmit = validation.isValid && cooldownSeconds == 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Slate950)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = GoldAccent,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Urgent Unlock Verification",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "Target: $targetLabel · Max 10-minute pass",
                        style = MaterialTheme.typography.labelMedium,
                        color = GoldSoft
                    )
                }
            }
            IconButton(onClick = onCancel) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextMuted)
            }
        }

        // Step 1: Reason Category
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Slate800),
            border = BorderStroke(1.dp, Slate700)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "1. Select Exact Reason Category",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ProofValidator.REASON_CATEGORIES.forEach { category ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = category },
                            label = { Text(category) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = GoldContainer,
                                selectedLabelColor = GoldSoft,
                                containerColor = Slate950,
                                labelColor = TextMuted
                            )
                        )
                    }
                }
            }
        }

        // Step 2: Specific Explanation (>= 40 chars, non-gibberish)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Slate800),
            border = BorderStroke(1.dp, Slate700)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "2. Specific Explanation",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "${explanation.trim().length}/${ProofValidator.MIN_EXPLANATION_CHARS} min",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (explanation.trim().length >= ProofValidator.MIN_EXPLANATION_CHARS) {
                            SuccessEmerald
                        } else {
                            GoldSoft
                        }
                    )
                }
                OutlinedTextField(
                    value = explanation,
                    onValueChange = { explanation = it },
                    placeholder = {
                        Text("Explain clearly what work/study task requires access right now...")
                    },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Step 3: Proof Image OR Verifiable Reference Link/ID
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Slate800),
            border = BorderStroke(1.dp, Slate700)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "3. Attach Proof (Photo/Screenshot OR Reference)",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { galleryLauncher.launch("image/*") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GoldAccent),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldSoft)
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Upload Image", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            val photoFile = createProofOutputFile(context)
                            pendingCameraFile = photoFile
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                photoFile
                            )
                            cameraLauncher.launch(uri)
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GoldAccent),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldSoft)
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Capture Photo", maxLines = 1)
                    }
                }

                if (previewBitmap != null) {
                    Image(
                        bitmap = previewBitmap,
                        contentDescription = "Attached proof preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }

                OutlinedTextField(
                    value = proofReference,
                    onValueChange = { proofReference = it },
                    label = { Text("Or enter verifiable URL / Ticket / Invoice / Roll ID") },
                    placeholder = { Text("https://... or INV-2026-402") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Local Validation Status Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (validation.isValid) SuccessContainer else DangerContainer
            ),
            border = BorderStroke(
                1.dp,
                if (validation.isValid) SuccessEmerald.copy(alpha = 0.5f) else DangerRed.copy(alpha = 0.5f)
            )
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (validation.isValid) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = if (validation.isValid) SuccessEmerald else DangerRed,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (validation.isValid) {
                            "Local verification passed — logged to Accountability DB"
                        } else {
                            "Complete all verification checks:"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                }
                validation.errors.forEach { err ->
                    Text(
                        text = "• $err",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextMuted
                    )
                }
            }
        }

        // 30-Second Mandatory Cooldown Bar
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Slate800),
            border = BorderStroke(1.dp, Slate700)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = GoldAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Mandatory Anti-Impulse Cooldown",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = if (cooldownSeconds > 0) "${cooldownSeconds}s" else "READY",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (cooldownSeconds > 0) GoldSoft else SuccessEmerald
                    )
                }
                val progress = 1f - (cooldownSeconds.toFloat() / ProofValidator.MANDATORY_COOLDOWN_SECONDS.toFloat())
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = if (cooldownSeconds == 0) SuccessEmerald else GoldAccent,
                    trackColor = Slate700
                )
            }
        }

        // Submit Button
        Button(
            onClick = {
                onApproved(
                    selectedCategory,
                    explanation,
                    savedProofImagePath,
                    proofReference
                )
            },
            enabled = canSubmit,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = GoldAccent,
                contentColor = Slate950,
                disabledContainerColor = Slate800,
                disabledContentColor = TextMuted
            )
        ) {
            Text(
                text = when {
                    cooldownSeconds > 0 -> "Request Unlock (Wait ${cooldownSeconds}s)"
                    !validation.isValid -> "Complete Proof Verification Above"
                    targetId == FocusPreferences.TARGET_SETTINGS_LOCK -> "Unlock Settings for 10 Minutes"
                    else -> "Request 10-Minute Emergency Pass"
                },
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(12.dp))
    }
}

private fun createProofOutputFile(context: Context): File {
    val proofsDir = File(context.filesDir, "proofs").apply { mkdirs() }
    return File(proofsDir, "proof_${System.currentTimeMillis()}.jpg")
}

private fun copyUriToProofFile(context: Context, uri: Uri): File? {
    return runCatching {
        val outFile = createProofOutputFile(context)
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(outFile).use { output ->
                input.copyTo(output)
            }
        }
        if (outFile.exists() && outFile.length() > 1024L) outFile else null
    }.getOrNull()
}
