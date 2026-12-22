package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.AiAgentEntity
import com.example.data.AppConstants
import com.example.data.EventEntity
import com.example.data.GalleryAssetEntity
import com.example.data.ProductEntity
import com.example.data.ValidationResult
import com.example.data.formatPriceCents
import com.example.ui.components.DangerPillButton
import com.example.ui.components.FeaturedCard
import com.example.ui.components.NoticeBanner
import com.example.ui.components.NoticeTone
import com.example.ui.components.PrimaryPillButton
import com.example.ui.components.SecondaryPillButton
import com.example.ui.components.StatusBadge
import com.example.ui.theme.Cream
import com.example.ui.theme.LineSubtle
import com.example.ui.theme.Magenta
import com.example.ui.theme.SurfaceGlass

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminEventsTab(
    events: List<EventEntity>,
    onSaveEvent: (String?, String, String, String, String, String, (ValidationResult<Unit>) -> Unit) -> Unit,
    onToggleArchiveEvent: (EventEntity) -> Unit,
    onDeleteEvent: (String) -> Unit,
) {
    var editingId by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    fun reset(msg: String = "") {
        editingId = null; title = ""; date = ""; time = ""; location = ""; description = ""; status = msg
    }

    FeaturedCard {
        Text("EVENT MANAGEMENT", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(date, { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(time, { time = it }, label = { Text("Time (e.g. 4:00 PM)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(location, { location = it }, label = { Text("Location") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(description, { description = it }, label = { Text("Description") }, minLines = 3, modifier = Modifier.fillMaxWidth())
        if (status.isNotEmpty()) NoticeBanner(status, tone = if (isError) NoticeTone.ERROR else NoticeTone.GOLD)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryPillButton(if (editingId == null) "Add event" else "Save changes", onClick = {
                onSaveEvent(editingId, title, date, time, location, description) { res ->
                    when (res) {
                        is ValidationResult.Ok -> {
                            isError = false
                            reset(if (editingId == null) "Event created." else "Event updated.")
                        }
                        is ValidationResult.Error -> {
                            isError = true
                            status = res.message
                        }
                    }
                }
            })
            if (editingId != null) SecondaryPillButton("Cancel edit") { reset() }
        }
        events.forEach { ev ->
            Surface(shape = MaterialTheme.shapes.small, color = SurfaceGlass, border = BorderStroke(1.dp, LineSubtle), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(ev.title, style = MaterialTheme.typography.titleMedium)
                        if (ev.archived) StatusBadge("Archived")
                    }
                    Text("${ev.date} · ${ev.location}", style = MaterialTheme.typography.bodySmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryPillButton("Edit") {
                            editingId = ev.id; title = ev.title; date = ev.date
                            time = ev.time; location = ev.location; description = ev.description
                            isError = false; status = "Editing \"${ev.title}\"."
                        }
                        SecondaryPillButton(if (ev.archived) "Restore" else "Archive") { onToggleArchiveEvent(ev) }
                        DangerPillButton("Delete") { onDeleteEvent(ev.id) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminProductsTab(
    products: List<ProductEntity>,
    onSaveProduct: (String?, String, String, String, String, String, Uri?, (ValidationResult<Unit>) -> Unit) -> Unit,
    onDeleteProduct: (ProductEntity) -> Unit,
) {
    var editingId by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("apparel") }
    var stock by remember { mutableStateOf("") }
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var status by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { imageUri = it }

    fun reset(msg: String = "") {
        editingId = null; name = ""; desc = ""; price = ""; stock = ""; imageUri = null; status = msg
    }

    FeaturedCard {
        Text("STORE MANAGEMENT", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(name, { name = it }, label = { Text("Product name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(desc, { desc = it }, label = { Text("Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(price, { price = it }, label = { Text("Price (USD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(stock, { stock = it }, label = { Text("Stock") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AppConstants.PRODUCT_CATEGORIES.forEach { opt ->
                FilterChip(
                    selected = category == opt,
                    onClick = { category = opt },
                    label = { Text(opt.replaceFirstChar { it.uppercase() }) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Magenta, selectedLabelColor = Cream),
                )
            }
        }
        SecondaryPillButton(if (imageUri == null) "Pick product image" else "Image selected", icon = Icons.Filled.Image) {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        if (status.isNotEmpty()) NoticeBanner(status, tone = if (isError) NoticeTone.ERROR else NoticeTone.GOLD)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryPillButton(if (editingId == null) "Add product" else "Save changes", onClick = {
                onSaveProduct(editingId, name, desc, price, category, stock, imageUri) { res ->
                    when (res) {
                        is ValidationResult.Ok -> {
                            isError = false
                            reset(if (editingId == null) "Product created." else "Product updated.")
                        }
                        is ValidationResult.Error -> {
                            isError = true; status = res.message
                        }
                    }
                }
            })
            if (editingId != null) SecondaryPillButton("Cancel edit") { reset() }
        }
        products.forEach { prod ->
            Surface(shape = MaterialTheme.shapes.small, color = SurfaceGlass, border = BorderStroke(1.dp, LineSubtle), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${prod.name} · ${formatPriceCents(prod.priceCents)}", style = MaterialTheme.typography.titleMedium)
                    Text("${prod.category} · ${prod.stock} in stock", style = MaterialTheme.typography.bodySmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryPillButton("Edit") {
                            editingId = prod.id; name = prod.name; desc = prod.description
                            price = String.format(java.util.Locale.US, "%.2f", prod.priceCents / 100.0)
                            category = prod.category; stock = prod.stock.toString(); imageUri = null
                            isError = false; status = "Editing \"${prod.name}\"."
                        }
                        DangerPillButton("Delete") { onDeleteProduct(prod) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminAgentsTab(
    agents: List<AiAgentEntity>,
    onSaveAgent: (String?, String, String, String, (ValidationResult<Unit>) -> Unit) -> Unit,
    onDeleteAgent: (AiAgentEntity) -> Unit,
) {
    var editingId by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf(AppConstants.AGENT_GUARDRAILS) }
    var status by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    fun reset(msg: String = "") {
        editingId = null; name = ""; desc = ""; prompt = AppConstants.AGENT_GUARDRAILS; status = msg
    }

    FeaturedCard {
        Text("AI ASSISTANT AGENTS", style = MaterialTheme.typography.headlineMedium)
        NoticeBanner("Every assistant automatically inherits the shared Anchor / Mirror / Reframe / Rapport guardrails and crisis guidance.")
        OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(desc, { desc = it }, label = { Text("Who is this for?") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(prompt, { prompt = it }, label = { Text("System prompt") }, minLines = 5, modifier = Modifier.fillMaxWidth())
        if (status.isNotEmpty()) NoticeBanner(status, tone = if (isError) NoticeTone.ERROR else NoticeTone.GOLD)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryPillButton(if (editingId == null) "Add assistant" else "Save changes", onClick = {
                onSaveAgent(editingId, name, desc, prompt) { res ->
                    when (res) {
                        is ValidationResult.Ok -> {
                            isError = false; reset(if (editingId == null) "Assistant created." else "Assistant updated.")
                        }
                        is ValidationResult.Error -> {
                            isError = true; status = res.message
                        }
                    }
                }
            })
            if (editingId != null) SecondaryPillButton("Cancel edit") { reset() }
        }
        agents.forEach { agent ->
            Surface(shape = MaterialTheme.shapes.small, color = SurfaceGlass, border = BorderStroke(1.dp, LineSubtle), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(agent.name, style = MaterialTheme.typography.titleMedium)
                        if (agent.builtIn) StatusBadge("Built-in", filledGold = true)
                    }
                    Text(agent.description, style = MaterialTheme.typography.bodySmall)
                    if (!agent.builtIn) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryPillButton("Edit") {
                                editingId = agent.id; name = agent.name; desc = agent.description; prompt = agent.systemPrompt
                                isError = false; status = "Editing \"${agent.name}\"."
                            }
                            DangerPillButton("Delete") { onDeleteAgent(agent) }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminArchiveTab(
    galleryAssets: List<GalleryAssetEntity>,
    onUploadGallery: (String, String, String, String, Uri, (ValidationResult<Unit>) -> Unit) -> Unit,
    onDeleteGallery: (GalleryAssetEntity) -> Unit,
) {
    var collection by remember { mutableStateOf("archive") }
    var category by remember { mutableStateOf("photos") }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var status by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { pickedUri = it }
    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { pickedUri = it }

    FeaturedCard {
        Text("ARCHIVE & GALLERY UPLOADS", style = MaterialTheme.typography.headlineMedium)
        Text("Collection", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AppConstants.ARCHIVE_COLLECTIONS.forEach { col ->
                FilterChip(
                    selected = collection == col,
                    onClick = { collection = col },
                    label = { Text(col.replaceFirstChar { it.uppercase() }) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Magenta, selectedLabelColor = Cream),
                )
            }
        }
        Text("Category", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            AppConstants.ARCHIVE_CATEGORIES.forEach { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = { category = cat },
                    label = { Text(cat.replaceFirstChar { it.uppercase() }) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Magenta, selectedLabelColor = Cream),
                )
            }
        }
        OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(description, { description = it }, label = { Text("Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryPillButton("Pick image", icon = Icons.Filled.Image) {
                imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            SecondaryPillButton("Pick PDF", icon = Icons.Filled.AttachFile) {
                docPicker.launch(arrayOf("application/pdf"))
            }
        }
        if (pickedUri != null) NoticeBanner("File selected and ready to upload (max 10 MB).")
        if (status.isNotEmpty()) NoticeBanner(status, tone = if (isError) NoticeTone.ERROR else NoticeTone.GOLD)
        PrimaryPillButton(
            text = "Add archive item",
            enabled = pickedUri != null && title.isNotBlank(),
            onClick = {
                val uri = pickedUri ?: return@PrimaryPillButton
                onUploadGallery(title, description, collection, category, uri) { res ->
                    when (res) {
                        is ValidationResult.Ok -> {
                            isError = false; status = "Upload saved to $collection/$category."
                            title = ""; description = ""; pickedUri = null
                        }
                        is ValidationResult.Error -> {
                            isError = true; status = res.message
                        }
                    }
                }
            },
        )
        galleryAssets.forEach { asset ->
            Surface(shape = MaterialTheme.shapes.small, color = SurfaceGlass, border = BorderStroke(1.dp, LineSubtle), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(asset.title, style = MaterialTheme.typography.titleMedium)
                    Text("${asset.collection} / ${asset.category}", style = MaterialTheme.typography.bodySmall)
                    if (asset.description.isNotBlank()) Text(asset.description, style = MaterialTheme.typography.bodyMedium)
                    DangerPillButton("Delete") { onDeleteGallery(asset) }
                }
            }
        }
    }
}
