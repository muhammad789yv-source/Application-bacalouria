package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private data class LegalSectionBlock(
    val title: String,
    val body: String,
    val icon: ImageVector = Icons.Filled.Shield,
)

@Composable
fun LegalInfoScreen(
    initialTab: Int = 0, // 0 = سياسة الاستخدام, 1 = من نحن, 2 = سياسة الخصوصية
    onClose: () -> Unit,
) {
    BackHandler { onClose() }

    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }

    val tabs = listOf("سياسة الاستخدام", "من نحن", "الخصوصية")

    val termsBlocks = remember {
        listOf(
            LegalSectionBlock(
                title = "1. الهدف من المنصة",
                body = "تطبيق «متراكم البكالوريا» منصة تعليمية مساعدة لطلاب الثانوية العامة والبكالوريا المصرية لتنظيم المذاكرة، متابعة المتراكم، حل الامتحانات الاختيارية والمقالية، وحضور الكورسات والمسابقات المباشرة.",
                icon = Icons.Filled.Description,
            ),
            LegalSectionBlock(
                title = "2. استخدام الحساب والأمان",
                body = "يُسجّل كل طالب بحساب Google الشخصي فقط. يمنع مشاركة حسابك أو أكواد تفعيل الكورسات مع الغير، كما يُنصح بتفعيل قفل التطبيق برمز PIN أو البصمة من قسم حسابي لحماية بياناتك.",
                icon = Icons.Filled.VerifiedUser,
            ),
            LegalSectionBlock(
                title = "3. الامتحانات والتصحيح بالذكاء الاصطناعي",
                body = "الامتحانات الاختيارية تُصحّح تلقائياً، أما الأسئلة المقالية فيمكن تصحيحها يدوياً من المعلم أو بمساعدة الذكاء الاصطناعي. درجات الذكاء الاصطناعي استرشادية وتهدف لمساعدتك على معرفة نقاط القوة والتحسين، وللمعلم دائماً القرار النهائي عند المراجعة.",
                icon = Icons.Filled.Info,
            ),
            LegalSectionBlock(
                title = "4. المحتوى والسلوك في المجتمع",
                body = "يُرجى الالتزام بالاحترام المتبادل داخل المنتدى والمناقشات والمسابقات المباشرة. يُمنع نشر أي محتوى مسيء أو مخالف للقانون أو ينتهك حقوق الملكية الفكرية. يحق للإدارة إزالة المخالفات أو تقييد الحسابات المخالفة.",
                icon = Icons.Filled.Shield,
            ),
            LegalSectionBlock(
                title = "5. حقوق الملكية والتحديثات",
                body = "جميع الكورسات والملخصات والأكواد المنشورة داخل التطبيق مخصصة للاستخدام الدراسي الشخصي فقط ولا يجوز إعادة بيعها أو توزيعها. قد نقوم بتحديث هذه السياسة عند إضافة ميزات جديدة مع إشعارك داخل التطبيق.",
                icon = Icons.Filled.Description,
            ),
        )
    }

    val aboutBlocks = remember {
        listOf(
            LegalSectionBlock(
                title = "رسالتنا",
                body = "نسعى في «متراكم البكالوريا» إلى مساعدة كل طالب على التغلب على تراكم الدروس وتنظيم وقته بذكاء، عبر تجربة تعليمية عربية متكاملة تجمع بين التخطيط اليومي، الكورسات المنظمة، الامتحانات التفاعلية، والتشجيع المستمر.",
                icon = Icons.Filled.Info,
            ),
            LegalSectionBlock(
                title = "ماذا يوفر التطبيق؟",
                body = "• خطة ذكية لتتبع الدروس المتراكمة والجدول اليومي ومؤقت التركيز (بومودورو).\n• كورسات فيديو وملازم PDF مع ميزة قفل الدروس بالتسلسل لضمان الفهم خطوة بخطوة.\n• منظومة امتحانات اختياري ومقالي مع توليد امتحانات من الملفات وتصحيح يدوي أو بالذكاء الاصطناعي وسجل «نتائجي».\n• مسابقات مباشرة، ساحة تحديات، منتدى طلابي، سبورة تفاعلية، ودعم مباشر.",
                icon = Icons.Filled.VerifiedUser,
            ),
            LegalSectionBlock(
                title = "المطوّر والجهة القائمة",
                body = "تم تطوير وتصميم منصة «متراكم البكالوريا» بواسطة محمد رمضان الحرباوي، بهدف تقديم أداة تعليمية عملية ومجانية الاستخدام لطلابنا، مع توفير دعم مباشر داخل التطبيق للرد على الاستفسارات والمقترحات.",
                icon = Icons.Filled.Shield,
            ),
            LegalSectionBlock(
                title = "التواصل والدعم",
                body = "إذا واجهتك أي مشكلة تقنية أو لديك اقتراح لتطوير المنصة، يمكنك مراسلتنا مباشرة من خلال قسم «الدعم المباشر» داخل التطبيق وسنكون سعداء بمساعدتك.",
                icon = Icons.Filled.Description,
            ),
        )
    }

    val privacyBlocks = remember {
        listOf(
            LegalSectionBlock(
                title = "1. البيانات التي نجمعها",
                body = "نجمع الحد الأدنى اللازم لتقديم الخدمة فقط: الاسم، البريد الإلكتروني (عبر تسجيل الدخول بـ Google)، الشعبة الدراسية، قائمة الدروس والجدول، نتائج الامتحانات، وأي ملفات أو رسائل يرفعها المستخدم طواعيةً.",
                icon = Icons.Filled.PrivacyTip,
            ),
            LegalSectionBlock(
                title = "2. كيف نستخدم بياناتك؟",
                body = "تُستخدم بياناتك لمزامنة تقدمك الدراسي عبر أجهزتك، عرض نتائجك وإحصائياتك في قسم «نتائجي»، تفعيل الكورسات المشترك فيها، وتحسين تجربتك داخل التطبيق. لا نبيع بياناتك أو نؤجرها لأي طرف ثالث على الإطلاق.",
                icon = Icons.Filled.Shield,
            ),
            LegalSectionBlock(
                title = "3. حماية وتخزين البيانات",
                body = "تُحفظ البيانات السحابية على خوادم Google Firebase المحمية بقواعد وصول صارمة تضمن أن كل طالب يصل فقط لبياناته الخاصة. كما تُحفظ إعدادات الأمان المحلية مثل رمز القفل مشفرة على جهازك.",
                icon = Icons.Filled.VerifiedUser,
            ),
            LegalSectionBlock(
                title = "4. الذكاء الاصطناعي والملفات المرفوعة",
                body = "عند استخدام ميزة توليد الامتحان من ملف أو تصحيح الإجابات المقالية بالذكاء الاصطناعي، يُرسل محتوى الملف أو الإجابة فقط لغرض معالجة الطلب وإنتاج الأسئلة أو التصحيح داخل جلستك التعليمية.",
                icon = Icons.Filled.Info,
            ),
            LegalSectionBlock(
                title = "5. حقوقك والتحكم في حسابك",
                body = "يمكنك تعديل بيانات ملفك الشخصي في أي وقت من قسم «حسابي»، أو تسجيل الخروج من جميع الجلسات، أو طلب حذف بياناتك وحسابك عبر التواصل مع إدارة المنصة من خلال قسم «الدعم المباشر».",
                icon = Icons.Filled.Description,
            ),
        )
    }

    val activeBlocks = when (activeTab) {
        1 -> aboutBlocks
        2 -> privacyBlocks
        else -> termsBlocks
    }

    val headerGradient = when (activeTab) {
        1 -> listOf(Color(0xFF0F766E), Color(0xFF0284C7))
        2 -> listOf(Color(0xFF4338CA), Color(0xFF6D28D9))
        else -> listOf(Color(0xFF1D4ED8), Color(0xFF0284C7))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "legal_header") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Brush.linearGradient(headerGradient))
                        .padding(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.18f))
                                .testTag("legal_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "رجوع",
                                tint = Color.White,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when (activeTab) {
                                    1 -> "من نحن"
                                    2 -> "سياسة الخصوصية"
                                    else -> "سياسة الاستخدام"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                            )
                            Text(
                                text = "متراكم البكالوريا • شفافية وأمان لطلابنا",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f),
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.18f),
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = when (activeTab) {
                                        1 -> Icons.Filled.Info
                                        2 -> Icons.Filled.PrivacyTip
                                        else -> Icons.Filled.Description
                                    },
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
            }

            item(key = "legal_tabs") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        tabs.forEachIndexed { idx, label ->
                            val selected = activeTab == idx
                            Surface(
                                onClick = { activeTab = idx },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                shadowElevation = if (selected) 2.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("legal_tab_$idx"),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 6.dp),
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            items(activeBlocks, key = { "${activeTab}_${it.title}" }) { block ->
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = block.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = block.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = block.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item(key = "legal_footer") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "آخر تحديث: 2026 • متراكم البكالوريا — تطوير: محمد رمضان الحرباوي",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }
            }
        }
    }
}
