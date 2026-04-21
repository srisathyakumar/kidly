package com.child.app

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.child.app.ui.theme.ChildControlTheme
import com.child.app.viewmodel.PersonalInfoViewModel

import androidx.compose.ui.tooling.preview.Preview
import com.child.app.viewmodel.PersonalInfoUiState

class PersonalInfoActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ChildControlTheme {
                PersonalInfoScreen(onBack = { finish() })
            }
        }
    }
}

@Composable
fun PersonalInfoScreen(
    onBack: () -> Unit,
    viewModel: PersonalInfoViewModel = viewModel()
) {
    PersonalInfoContent(
        uiState = viewModel.uiState,
        onBack = onBack,
        onNameChange = viewModel::updateName,
        onPhoneChange = viewModel::updatePhone,
        onHomeAddressChange = viewModel::updateHomeAddress,
        onWorkAddressChange = viewModel::updateWorkAddress,
        onSave = viewModel::saveChanges,
        clearSuccess = viewModel::clearSuccess,
        clearError = viewModel::clearError
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalInfoContent(
    uiState: PersonalInfoUiState,
    onBack: () -> Unit,
    onNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onHomeAddressChange: (String) -> Unit,
    onWorkAddressChange: (String) -> Unit,
    onSave: () -> Unit,
    clearSuccess: () -> Unit,
    clearError: () -> Unit
) {
    val context = LocalContext.current
    val primaryColor = Color(0xFF6C63FF)

    LaunchedEffect(uiState.isSuccess) {
        if (uiState.isSuccess) {
            Toast.makeText(context, "Changes saved successfully", Toast.LENGTH_SHORT).show()
            clearSuccess()
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        uiState.errorMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            clearError()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.Default.ChevronLeft,
                        contentDescription = "Back",
                        modifier = Modifier.size(28.dp),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "Personal info",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }

            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = primaryColor)
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 16.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Spacer(modifier = Modifier.height(12.dp))

                    // Avatar Card
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(horizontal = 20.dp, vertical = 16.dp)
                                .fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .background(primaryColor, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = uiState.name.takeIf { it.isNotEmpty() }?.take(1)?.uppercase() ?: "S",
                                    color = Color.White,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Editable Fields Card
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth(),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(modifier = Modifier.padding(vertical = 8.dp)) {
                            ProfileRow(label = "Name", value = uiState.name, onValueChange = onNameChange)
                            FieldDivider()
                            ProfileRow(label = "Gender", value = uiState.gender, isEditable = false)
                            FieldDivider()
                            ProfileRow(label = "Birthday", value = uiState.birthday, isEditable = false)
                            FieldDivider()
                            ProfileRow(label = "Phone", value = uiState.phone, onValueChange = onPhoneChange)
                            FieldDivider()
                            ProfileRow(label = "Email", value = uiState.email, isEditable = false, alpha = 0.6f)
                            FieldDivider()
                            ProfileRow(label = "Language", value = uiState.language, isEditable = false)
                            FieldDivider()
                            ProfileRow(label = "Home", value = uiState.homeAddress, onValueChange = onHomeAddressChange)
                            FieldDivider()
                            ProfileRow(label = "Work", value = uiState.workAddress, onValueChange = onWorkAddressChange)
                            FieldDivider()
                            ProfileRow(label = "Password", value = "Change password", isEditable = false)
                        }
                    }

                    // Save Button
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = onSave,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                        contentPadding = PaddingValues(vertical = 18.dp),
                        enabled = !uiState.isSaving
                    ) {
                        if (uiState.isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text("Save changes", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PersonalInfoPreview() {
    ChildControlTheme {
        PersonalInfoContent(
            uiState = PersonalInfoUiState(
                name = "Satya",
                email = "satya@example.com",
                gender = "Male",
                phone = "+1234567890",
                birthday = "01-01-1990",
                language = "English",
                homeAddress = "123 Home St",
                workAddress = "456 Work Ave"
            ),
            onBack = {},
            onNameChange = {},
            onPhoneChange = {},
            onHomeAddressChange = {},
            onWorkAddressChange = {},
            onSave = {},
            clearSuccess = {},
            clearError = {}
        )
    }
}


@Composable
fun FieldDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 20.dp),
        thickness = 0.5.dp,
        color = Color.LightGray.copy(alpha = 0.3f)
    )
}

@Composable
fun ProfileRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit = {},
    isEditable: Boolean = true,
    alpha: Float = 1f
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .let { if (alpha < 1f) it.then(Modifier.alpha(alpha)) else it },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            modifier = Modifier.width(100.dp),
            color = Color.Gray,
            fontSize = 14.sp
        )
        if (isEditable) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                textStyle = LocalTextStyle.current.copy(
                    fontSize = 15.sp,
                    color = Color.Black
                ),
                singleLine = true
            )
        } else {
            Text(
                text = value,
                fontSize = 15.sp,
                color = Color.Black,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
