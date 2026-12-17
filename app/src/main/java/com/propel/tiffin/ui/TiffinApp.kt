
package com.propel.tiffin.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.propel.tiffin.KitchenListState
import com.propel.tiffin.TiffinUiState
import com.propel.tiffin.TiffinViewModel
import com.propel.tiffin.data.Kitchen
import com.propel.tiffin.data.SubscriptionStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class Screen { LIST, DETAIL, PAYWALL, PURCHASE_SUCCESS }

@Composable
fun TiffinApp(state: TiffinUiState, viewModel: TiffinViewModel) {
    var screen by rememberSaveable { mutableStateOf(Screen.LIST) }
    var selectedKitchenId by rememberSaveable { mutableStateOf<Int?>(null) }
    val kitchenListState = rememberLazyListState()
    val kitchens = (state.listState as? KitchenListState.Success)?.kitchens.orEmpty()
    val selectedKitchen = kitchens.firstOrNull { it.id == selectedKitchenId }

    LaunchedEffect(state.isReady, state.showPaywall, state.subscriptionStatus, state.showTrialConfirmation) {
        if (state.isReady && state.showPaywall && !state.hasEntitlement) screen = Screen.PAYWALL
        if (state.showTrialConfirmation) screen = Screen.PURCHASE_SUCCESS
        if (state.hasEntitlement && screen == Screen.PAYWALL) screen = Screen.LIST
    }

    if (state.showPlanActivatedMessage) {
        AlertDialog(
            onDismissRequest = viewModel::dismissPlanActivatedMessage,
            title = { Text("Tiffin Plus is now active") },
            text = {
                Text("Your 24-hour trial has ended. The ₹249/month plan is now marked active in this demo. No real payment was taken.")
            },
            confirmButton = {
                TextButton(onClick = viewModel::dismissPlanActivatedMessage) {
                    Text("Continue")
                }
            }
        )
    }

    BackHandler(enabled = state.isReady && screen != Screen.LIST) {
        when (screen) {
            Screen.DETAIL -> screen = Screen.LIST
            Screen.PAYWALL -> {
                viewModel.closePaywall()
                screen = if (selectedKitchenId != null) Screen.DETAIL else Screen.LIST
            }
            Screen.PURCHASE_SUCCESS -> {
                viewModel.dismissTrialConfirmation()
                screen = Screen.LIST
            }
            Screen.LIST -> Unit
        }
    }

    MaterialTheme {
        Surface(
            Modifier.fillMaxSize().safeDrawingPadding(),
            color = MaterialTheme.colorScheme.background
        ) {
            if (!state.isReady) {
                TiffinBrandSplash()
            } else {
                when (screen) {
                    Screen.LIST -> KitchenListScreen(
                        state = state,
                        listState = kitchenListState,
                        onKitchenClick = { kitchen ->
                            viewModel.selectKitchen(kitchen)
                            selectedKitchenId = kitchen.id
                            screen = Screen.DETAIL
                        },
                        onRetry = viewModel::retryKitchens
                    )

                    Screen.DETAIL -> {
                        if (selectedKitchen == null && state.listState == KitchenListState.Loading) {
                            Box(
                                Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        } else if (selectedKitchen == null) {
                            screen = Screen.LIST
                        } else {
                            KitchenDetailScreen(
                                kitchen = selectedKitchen,
                                isPaid = state.hasEntitlement,
                                isTrial = state.subscriptionStatus == SubscriptionStatus.TRIAL_ACTIVE,
                                subscriptionName = state.subscriptionName,
                                purchaseTimeMillis = state.trialStartMillis,
                                trialExpiryMillis = state.trialExpiryMillis,
                                onBack = { screen = Screen.LIST },
                                onSubscribe = {
                                    if (!state.hasEntitlement) {
                                        viewModel.openPaywall()
                                        screen = Screen.PAYWALL
                                    }
                                }
                            )
                        }
                    }

                    Screen.PAYWALL -> PaywallScreen(
                        isSaving = state.isPurchaseSaving,
                        onBack = {
                            viewModel.closePaywall()
                            screen = if (selectedKitchenId != null) Screen.DETAIL else Screen.LIST
                        },
                        onPurchase = viewModel::purchase
                    )

                    Screen.PURCHASE_SUCCESS -> PurchaseSuccessScreen(
                        subscriptionName = state.subscriptionName,
                        purchaseTimeMillis = state.trialStartMillis,
                        trialExpiryMillis = state.trialExpiryMillis,
                        onContinue = {
                            viewModel.dismissTrialConfirmation()
                            screen = Screen.LIST
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun Header(
    title: String,
    subtitle: String? = null,
    back: (() -> Unit)? = null
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (back != null) {
            IconButton(onClick = back) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Spacer(Modifier.width(4.dp))
        }

        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Text(subtitle, fontSize = 13.sp, color = Color(0xFF777F78))
            }
        }

        if (back == null) {
            androidx.compose.foundation.Image(
                painter = painterResource(
                    com.propel.tiffin.R.drawable.tiffin_mark
                ),
                contentDescription = "TIFFIN icon",
                modifier = Modifier.size(52.dp),
                contentScale = ContentScale.Fit
            )
        }
    }
}

@Composable
private fun KitchenFoodImage(
    kitchen: Kitchen,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val imageRes = remember(context, kitchen.imageName) {
        context.resources.getIdentifier(
            kitchen.imageName,
            "drawable",
            context.packageName
        )
    }

    androidx.compose.foundation.Image(
        painter = painterResource(
            id = if (imageRes != 0) {
                imageRes
            } else {
                com.propel.tiffin.R.drawable.tiffin_mark
            }
        ),
        contentDescription = "Food from ${kitchen.name}",
        modifier = modifier,
        contentScale = ContentScale.Crop
    )
}

@Composable
private fun KitchenListScreen(
    state: TiffinUiState,
    listState: LazyListState,
    onKitchenClick: (Kitchen) -> Unit,
    onRetry: () -> Unit
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        userScrollEnabled = true
    ) {
        item(key = "list_header") {
            Header(
                "Good food,\nclose to home.",
                "Discover today's home kitchens"
            )
        }

        if (state.hasEntitlement && state.trialStartMillis != null) {
            item(key = "subscription_status") {
                SubscriptionStatusCard(
                    state.subscriptionName,
                    state.subscriptionStatus,
                    state.trialExpiryMillis
                )
            }
        }

        when (val list = state.listState) {
            KitchenListState.Loading -> item(key = "loading") {
                Box(
                    Modifier.fillParentMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            KitchenListState.Empty -> item(key = "empty") {
                EmptyState(
                    "No kitchens available",
                    "Please check back a little later."
                )
            }

            is KitchenListState.Error -> item(key = "error") {
                EmptyState(
                    "We couldn't load kitchens",
                    list.message,
                    "Try again",
                    onRetry
                )
            }

            is KitchenListState.Success -> {
                item(key = "kitchen_count") {
                    Text(
                        "${list.kitchens.size} HOME KITCHENS",
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                        color = Color(0xFF778078),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                }

                items(
                    items = list.kitchens,
                    key = { kitchen -> "kitchen_${kitchen.id}" },
                    contentType = { "kitchen_card" }
                ) { kitchen ->
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        KitchenCard(
                            kitchen,
                            onClick = { onKitchenClick(kitchen) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KitchenCard(
    kitchen: Kitchen,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(88.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFE9EFE6))
            ) {
                KitchenFoodImage(
                    kitchen = kitchen,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Spacer(Modifier.width(14.dp))

            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    kitchen.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    kitchen.cuisine,
                    color = Color(0xFF788078),
                    fontSize = 12.sp
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "●",
                        color = if (kitchen.isVeg) {
                            Color(0xFF398653)
                        } else {
                            Color(0xFFB45A45)
                        },
                        fontSize = 10.sp
                    )

                    Text(
                        if (kitchen.isVeg) " Veg" else " Non-veg",
                        fontSize = 11.sp,
                        color = Color(0xFF69736B)
                    )

                    Spacer(Modifier.width(9.dp))

                    Text(
                        "★ ${"%.1f".format(Locale.US, kitchen.rating)}",
                        fontSize = 11.sp,
                        color = Color(0xFF9A6B24),
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Text(
                    "₹${kitchen.price} / tiffin",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }

            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "View kitchen",
                tint = Color(0xFF879087)
            )
        }
    }
}

@Composable
private fun KitchenDetailScreen(
    kitchen: Kitchen,
    isPaid: Boolean,
    isTrial: Boolean,
    subscriptionName: String,
    purchaseTimeMillis: Long?,
    trialExpiryMillis: Long?,
    onBack: () -> Unit,
    onSubscribe: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = 8.dp,
            bottom = 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "detail_header") {
            Header("Kitchen details", kitchen.cuisine, onBack)
        }

        if (isPaid && trialExpiryMillis != null) {
            item(key = "subscription_status") {
                SubscriptionStatusCard(
                    subscriptionName,
                    if (isTrial) {
                        SubscriptionStatus.TRIAL_ACTIVE
                    } else {
                        SubscriptionStatus.PAID_ACTIVE
                    },
                    trialExpiryMillis,
                    horizontalPadding = 0.dp
                )
            }
        }

        item(key = "kitchen_hero") {
            Box(
                Modifier.fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFFE6EEE3))
            ) {
                KitchenFoodImage(
                    kitchen = kitchen,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        item(key = "kitchen_information") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    kitchen.name,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    kitchen.description,
                    color = Color(0xFF707A71),
                    lineHeight = 21.sp
                )

                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InfoPill("★ ${"%.1f".format(Locale.US, kitchen.rating)} rating")
                    InfoPill(if (kitchen.isVeg) "100% vegetarian" else "Includes non-veg")
                    InfoPill("₹${kitchen.price} / meal")
                }
            }
        }

        item(key = "weekly_menu_heading") {
            Text(
                "THIS WEEK'S MENU",
                fontSize = 12.sp,
                letterSpacing = 1.3.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        if (isPaid) {
            items(kitchen.weeklyMenu, key = { "menu_${it.day}" }) { meal ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFFF5F6F1)
                    )
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            meal.day,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            MealMenuCard(
                                title = "LUNCH",
                                time = "12:00–2:00 PM",
                                meal = meal.lunch,
                                icon = "☀",
                                background = Color(0xFFFFF1DC),
                                accent = Color(0xFFAD6825),
                                modifier = Modifier.weight(1f)
                            )

                            MealMenuCard(
                                title = "DINNER",
                                time = "7:00–9:00 PM",
                                meal = meal.dinner,
                                icon = "☾",
                                background = Color(0xFFE9EEF8),
                                accent = Color(0xFF536A9A),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item(key = "delivery_slots") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "DELIVERY SLOTS",
                        fontSize = 12.sp,
                        letterSpacing = 1.3.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        "Lunch · 12:00–2:00 PM     Dinner · 7:00–9:00 PM",
                        fontSize = 13.sp,
                        color = Color(0xFF526057)
                    )
                }
            }
        } else {
            item(key = "locked_menu") {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFFF0F3ED)
                    ),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(18.dp)) {
                        Text(
                            "Weekly menu & delivery slots are locked",
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            "Start the ₹1 demo trial to unlock the full weekly menu and available delivery slots for 24 hours.",
                            modifier = Modifier.padding(top = 6.dp),
                            color = Color(0xFF68756B),
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                    }
                }
            }
        }

        item(key = "subscribe_action") {
            Button(
                onClick = onSubscribe,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    if (isPaid) {
                        "Subscription active"
                    } else {
                        "Explore subscription  ·  ₹1 trial"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun TiffinBrandSplash() {
    Box(
        modifier = Modifier.fillMaxSize()
            .background(Color(0xFFFFF9F0)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            androidx.compose.foundation.Image(
                painter = painterResource(
                    com.propel.tiffin.R.drawable.tiffin_splash
                ),
                contentDescription = "TIFFIN Home Cooked Heart Felt logo",
                modifier = Modifier
                    .size(180.dp)
                    .clip(RoundedCornerShape(28.dp)),
                contentScale = ContentScale.Fit
            )

            Spacer(Modifier.height(28.dp))

            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = Color(0xFF245B45),
                strokeWidth = 2.dp
            )
        }
    }
}

@Composable
private fun MealMenuCard(
    title: String,
    time: String,
    meal: String,
    icon: String,
    background: Color,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = background,
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    icon,
                    color = accent,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    title,
                    color = accent,
                    fontSize = 11.sp,
                    letterSpacing = 0.8.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Text(
                time,
                color = accent.copy(alpha = 0.85f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            )

            Text(
                meal,
                color = Color(0xFF26352B),
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun InfoPill(text: String) {
    Surface(
        color = Color(0xFFE9F0E8),
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            fontSize = 10.sp,
            color = Color(0xFF315B43),
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun PaywallScreen(
    isSaving: Boolean,
    onBack: () -> Unit,
    onPurchase: () -> Unit
) {
    val renewalDate = remember {
        SimpleDateFormat(
            "dd MMMM yyyy, hh:mm a",
            Locale.getDefault()
        ).format(Date(System.currentTimeMillis() + 24 * 60 * 60 * 1000L))
    }

    Column(
        Modifier.fillMaxSize().padding(22.dp).verticalScroll(rememberScrollState())
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = onBack, enabled = !isSaving) {
                Text("Not now")
            }
        }

        Spacer(Modifier.height(16.dp))

        Box(
            Modifier.size(64.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFFE7EFE7)),
            contentAlignment = Alignment.Center
        ) {
            Text("🌿", fontSize = 32.sp)
        }

        Spacer(Modifier.height(22.dp))

        Text(
            "Make everyday\nmeals feel special.",
            fontSize = 32.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(Modifier.height(10.dp))

        Text(
            "Unlock weekly menus and convenient delivery slots from your favourite home kitchens.",
            color = Color(0xFF737C74),
            lineHeight = 22.sp
        )

        Spacer(Modifier.height(28.dp))

        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(Modifier.padding(22.dp)) {
                Text(
                    "START YOUR TRIAL",
                    fontSize = 11.sp,
                    letterSpacing = 1.3.sp,
                    color = Color(0xFF748076),
                    fontWeight = FontWeight.Bold
                )

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        "₹1",
                        fontSize = 42.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        "  due now (simulated)",
                        modifier = Modifier.padding(bottom = 8.dp),
                        color = Color(0xFF778078),
                        fontSize = 13.sp
                    )
                }

                HorizontalDivider(
                    Modifier.padding(vertical = 16.dp),
                    color = Color(0xFFECEFEA)
                )

                Text(
                    "THEN YOUR MONTHLY PLAN",
                    fontSize = 11.sp,
                    letterSpacing = 1.1.sp,
                    color = Color(0xFF748076),
                    fontWeight = FontWeight.Bold
                )

                Text(
                    "₹249 / month",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    "₹249/month is scheduled to activate on $renewalDate, exactly 24 hours after trial activation. This is a simulation: no real payment or recurring charge is processed.",
                    color = Color(0xFF707A71),
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        Button(
            onClick = onPurchase,
            enabled = !isSaving,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Text(
                    "Confirm simulated ₹1 purchase",
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Text(
            "Simulation only. No money is charged and no real subscription is created.",
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            color = Color(0xFF89918A),
            fontSize = 11.sp,
            lineHeight = 16.sp
        )

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun PurchaseSuccessScreen(
    subscriptionName: String,
    purchaseTimeMillis: Long?,
    trialExpiryMillis: Long?,
    onContinue: () -> Unit
) {
    val purchaseDate = purchaseTimeMillis?.let { formatDate(it) } ?: "Not available"
    val renewalDate = trialExpiryMillis?.let { formatDate(it) } ?: "Not available"

    Column(
        Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(76.dp)
                .clip(CircleShape)
                .background(Color(0xFFE5F3E8)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "✓",
                fontSize = 42.sp,
                color = Color(0xFF267443),
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(20.dp))

        Text(
            "Your 24-hour trial is active",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Text(
            "Your simulated ₹1 purchase was successful.",
            modifier = Modifier.padding(top = 8.dp),
            color = Color(0xFF707A71)
        )

        Spacer(Modifier.height(24.dp))

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SubscriptionDetailRow("Plan", subscriptionName)
                SubscriptionDetailRow("Status", "TRIAL_ACTIVE")
                SubscriptionDetailRow("Trial payment", "₹1 (simulated)")
                SubscriptionDetailRow("Monthly plan", "₹249 / month")
                SubscriptionDetailRow("Activated", purchaseDate)
                SubscriptionDetailRow("Illustrative next date", renewalDate)
            }
        }

        Spacer(Modifier.height(14.dp))

        Text(
            "Weekly menus and delivery slots are unlocked during the trial. At the displayed time, the app will mark the ₹249/month plan active in this demo. No real payment is processed.",
            color = Color(0xFF7A847C),
            fontSize = 12.sp,
            lineHeight = 18.sp
        )

        Spacer(Modifier.height(24.dp))

        Button(
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Continue to kitchens")
        }
    }
}

@Composable
private fun SubscriptionStatusCard(
    subscriptionName: String,
    status: SubscriptionStatus,
    expiryMillis: Long?,
    horizontalPadding: androidx.compose.ui.unit.Dp = 16.dp
) {
    val statusLabel = if (status == SubscriptionStatus.TRIAL_ACTIVE) {
        "TRIAL ACTIVE"
    } else {
        "SUBSCRIPTION ACTIVE"
    }

    val nextDate = expiryMillis?.let { formatDate(it) } ?: "Active"

    Card(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFFEAF4EC)
        )
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "✓",
                    color = Color(0xFF267443),
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.width(8.dp))

                Text(
                    statusLabel,
                    color = Color(0xFF267443),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }

            Text(
                subscriptionName,
                modifier = Modifier.padding(top = 3.dp),
                fontWeight = FontWeight.SemiBold
            )

            if (status == SubscriptionStatus.TRIAL_ACTIVE) {
                Text(
                    "₹1 trial purchase · Plan activates: $nextDate",
                    color = Color(0xFF607366),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 3.dp)
                )

                Text(
                    "After 24 hours, your ₹249/month plan automatically activates.",
                    color = Color(0xFF607366),
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )

                Text(
                    "Demo only — no real payment is processed.",
                    color = Color(0xFF788078),
                    fontSize = 10.sp,
                    modifier = Modifier.padding(top = 3.dp)
                )
            } else {
                Text(
                    "₹249/month demo plan · Active",
                    color = Color(0xFF607366),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun SubscriptionDetailRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color(0xFF788078), fontSize = 13.sp)

        Spacer(Modifier.width(12.dp))

        Text(
            value,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp
        )
    }
}

private fun formatDate(timeMillis: Long): String =
    SimpleDateFormat(
        "dd MMM yyyy, hh:mm a",
        Locale.getDefault()
    ).format(Date(timeMillis))

@Composable
private fun EmptyState(
    title: String,
    message: String,
    action: String? = null,
    onAction: (() -> Unit)? = null
) {
    Box(
        Modifier.fillMaxSize().padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("🍃", fontSize = 42.sp)

            Spacer(Modifier.height(12.dp))

            Text(
                title,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(6.dp))

            Text(message, color = Color(0xFF778078))

            if (action != null && onAction != null) {
                Spacer(Modifier.height(14.dp))

                OutlinedButton(onClick = onAction) {
                    Text(action)
                }
            }
        }
    }
}
