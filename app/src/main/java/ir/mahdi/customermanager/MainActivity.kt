package ir.mahdi.customermanager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewModelScope
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Entity(tableName = "customers")
data class Customer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullName: String,
    val phone: String,
    val email: String = "",
    val address: String = ""
)

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers ORDER BY fullName COLLATE NOCASE")
    fun observeAll(): Flow<List<Customer>>

    @Query("SELECT COUNT(*) FROM customers")
    fun observeCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(customer: Customer)

    @Update
    suspend fun update(customer: Customer)

    @Delete
    suspend fun delete(customer: Customer)
}

@Database(entities = [Customer::class], version = 1, exportSchema = false)
abstract class CustomerDatabase : RoomDatabase() {
    abstract fun customerDao(): CustomerDao

    companion object {
        @Volatile private var INSTANCE: CustomerDatabase? = null
        fun get(context: android.content.Context): CustomerDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CustomerDatabase::class.java,
                    "customers.db"
                ).build().also { INSTANCE = it }
            }
    }
}

class CustomerViewModel(private val dao: CustomerDao) : ViewModel() {
    val customers = dao.observeAll().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )
    val customerCount = dao.observeCount().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), 0
    )

    fun save(customer: Customer, onDone: () -> Unit) = viewModelScope.launch {
        if (customer.id == 0L) dao.insert(customer) else dao.update(customer)
        onDone()
    }

    fun delete(customer: Customer) = viewModelScope.launch { dao.delete(customer) }
}

class CustomerViewModelFactory(private val dao: CustomerDao) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(CustomerViewModel::class.java)) {
            return CustomerViewModel(dao) as T
        }
        error("Unknown ViewModel class")
    }
}

private enum class Page { DASHBOARD, CUSTOMERS, FORM }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val dao = CustomerDatabase.get(applicationContext).customerDao()
        setContent {
            val vm: CustomerViewModel = viewModel(factory = CustomerViewModelFactory(dao))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                CustomerManagerTheme { CustomerManagerApp(vm) }
            }
        }
    }
}

@Composable
fun CustomerManagerTheme(content: @Composable () -> Unit) {
    val colors = lightColorScheme(
        primary = androidx.compose.ui.graphics.Color(0xFF315C9B),
        secondary = androidx.compose.ui.graphics.Color(0xFF477A72),
        background = androidx.compose.ui.graphics.Color(0xFFF5F7FB),
        surface = androidx.compose.ui.graphics.Color.White
    )
    MaterialTheme(colorScheme = colors, content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerManagerApp(vm: CustomerViewModel) {
    var loggedIn by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf(Page.DASHBOARD) }
    var editing by remember { mutableStateOf<Customer?>(null) }
    val customers by vm.customers.collectAsState()
    val count by vm.customerCount.collectAsState()

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        if (!loggedIn) {
            LoginScreen(onLogin = { loggedIn = true })
        } else {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text("مدیریت مشتریان", fontWeight = FontWeight.Bold) },
                        actions = {
                            IconButton(onClick = { loggedIn = false }) {
                                Icon(Icons.Default.Logout, contentDescription = "خروج")
                            }
                        }
                    )
                },
                bottomBar = {
                    NavigationBar {
                        NavigationBarItem(
                            selected = page == Page.DASHBOARD,
                            onClick = { page = Page.DASHBOARD },
                            icon = { Icon(Icons.Default.Dashboard, null) },
                            label = { Text("داشبورد") }
                        )
                        NavigationBarItem(
                            selected = page == Page.CUSTOMERS,
                            onClick = { page = Page.CUSTOMERS },
                            icon = { Icon(Icons.Default.People, null) },
                            label = { Text("مشتریان") }
                        )
                    }
                },
                floatingActionButton = {
                    if (page != Page.FORM) {
                        FloatingActionButton(onClick = {
                            editing = null
                            page = Page.FORM
                        }) { Icon(Icons.Default.Add, contentDescription = "افزودن مشتری") }
                    }
                }
            ) { padding ->
                when (page) {
                    Page.DASHBOARD -> DashboardScreen(
                        count = count,
                        recent = customers.take(3),
                        modifier = Modifier.padding(padding),
                        onCustomers = { page = Page.CUSTOMERS }
                    )
                    Page.CUSTOMERS -> CustomerListScreen(
                        customers = customers,
                        modifier = Modifier.padding(padding),
                        onEdit = { editing = it; page = Page.FORM },
                        onDelete = vm::delete
                    )
                    Page.FORM -> CustomerFormScreen(
                        customer = editing,
                        modifier = Modifier.padding(padding),
                        onCancel = { page = Page.CUSTOMERS },
                        onSave = { customer ->
                            vm.save(customer) { page = Page.CUSTOMERS }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun LoginScreen(onLogin: () -> Unit) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Default.PeopleAlt, null, tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(68.dp))
        Spacer(Modifier.height(16.dp))
        Text("خوش آمدید", style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold)
        Text("برای ورود به پنل، اطلاعات خود را وارد کنید",
            style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(
            value = username, onValueChange = { username = it; error = false },
            label = { Text("نام کاربری") }, leadingIcon = { Icon(Icons.Default.Person, null) },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = password, onValueChange = { password = it; error = false },
            label = { Text("رمز عبور") }, leadingIcon = { Icon(Icons.Default.Lock, null) },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        if (error) {
            Text("نام کاربری یا رمز عبور اشتباه است", color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = { if (username == "admin" && password == "123456") onLogin() else error = true },
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) { Text("ورود به برنامه") }
        Spacer(Modifier.height(10.dp))
        Text("حساب آزمایشی: admin / 123456",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun DashboardScreen(
    count: Int,
    recent: List<Customer>,
    modifier: Modifier = Modifier,
    onCustomers: () -> Unit
) {
    Column(modifier.fillMaxSize().padding(20.dp)) {
        Text("داشبورد", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text("خلاصه وضعیت مشتریان", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(22.dp)) {
                Icon(Icons.Default.Groups, null, tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(32.dp))
                Spacer(Modifier.height(12.dp))
                Text("تعداد کل مشتریان", color = MaterialTheme.colorScheme.onPrimary)
                Text(count.toString(), style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("مشتریان اخیر", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            TextButton(onClick = onCustomers) { Text("مشاهده همه") }
        }
        if (recent.isEmpty()) {
            EmptyState("هنوز مشتری‌ای ثبت نشده است")
        } else {
            recent.forEach { CustomerRow(it, onEdit = onCustomers, onDelete = {}) }
        }
    }
}

@Composable
fun CustomerListScreen(
    customers: List<Customer>,
    modifier: Modifier = Modifier,
    onEdit: (Customer) -> Unit,
    onDelete: (Customer) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<Customer?>(null) }
    val filtered = customers.filter {
        it.fullName.contains(query, ignoreCase = true) ||
            it.phone.contains(query, ignoreCase = true)
    }

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(16.dp))
        Text("لیست مشتریان", style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("جستجو بر اساس نام یا شماره تماس") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                    Icon(Icons.Default.Close, contentDescription = "پاک کردن")
                }
            },
            singleLine = true
        )
        Spacer(Modifier.height(12.dp))
        if (filtered.isEmpty()) {
            EmptyState(if (query.isBlank()) "هنوز مشتری‌ای ثبت نشده است" else "مشتری‌ای پیدا نشد")
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 90.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered, key = { it.id }) { customer ->
                    CustomerRow(customer, onEdit = { onEdit(customer) },
                        onDelete = { pendingDelete = customer })
                }
            }
        }
    }

    pendingDelete?.let { customer ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("حذف مشتری") },
            text = { Text("آیا از حذف «${customer.fullName}» مطمئن هستید؟") },
            confirmButton = {
                TextButton(onClick = { onDelete(customer); pendingDelete = null }) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("انصراف") }
            }
        )
    }
}

@Composable
fun CustomerRow(customer: Customer, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.AccountCircle, null, tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(42.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(customer.fullName, fontWeight = FontWeight.Bold)
                Text(customer.phone, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (customer.email.isNotBlank()) Text(customer.email,
                    style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "ویرایش") }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "حذف",
                tint = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
fun CustomerFormScreen(
    customer: Customer?,
    modifier: Modifier = Modifier,
    onCancel: () -> Unit,
    onSave: (Customer) -> Unit
) {
    var name by remember(customer?.id) { mutableStateOf(customer?.fullName.orEmpty()) }
    var phone by remember(customer?.id) { mutableStateOf(customer?.phone.orEmpty()) }
    var email by remember(customer?.id) { mutableStateOf(customer?.email.orEmpty()) }
    var address by remember(customer?.id) { mutableStateOf(customer?.address.orEmpty()) }
    var error by remember { mutableStateOf(false) }

    Column(modifier.fillMaxSize().padding(20.dp)) {
        Text(if (customer == null) "تعریف مشتری جدید" else "ویرایش مشتری",
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        OutlinedTextField(name, { name = it; error = false }, label = { Text("نام و نام خانوادگی *") },
            modifier = Modifier.fillMaxWidth(), singleLine = true)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(phone, { phone = it; error = false }, label = { Text("شماره تماس *") },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(email, { email = it }, label = { Text("ایمیل") },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(address, { address = it }, label = { Text("آدرس") },
            modifier = Modifier.fillMaxWidth(), minLines = 3)
        if (error) {
            Text("نام و شماره تماس الزامی هستند", color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(22.dp))
        Button(onClick = {
            if (name.isBlank() || phone.isBlank()) error = true
            else onSave(Customer(customer?.id ?: 0, name.trim(), phone.trim(),
                email.trim(), address.trim()))
        }, modifier = Modifier.fillMaxWidth().height(50.dp)) {
            Text("ذخیره اطلاعات")
        }
        TextButton(onClick = onCancel, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text("انصراف")
        }
    }
}

@Composable
fun EmptyState(message: String) {
    Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.PersonSearch, null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(42.dp))
            Spacer(Modifier.height(8.dp))
            Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
