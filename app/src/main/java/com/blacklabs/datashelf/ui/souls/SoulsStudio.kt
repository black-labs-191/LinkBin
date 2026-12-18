package com.blacklabs.datashelf.ui.souls

import androidx.compose.foundation.*
import com.blacklabs.datashelf.souls.SoulsRepo
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.datashelf.VaultViewModel
import com.blacklabs.datashelf.souls.SoulsLocal
import com.blacklabs.datashelf.ui.nav.*
import com.blacklabs.datashelf.ui.theme.ThemeEngine

private data class Action(val title: String, val icon: ImageVector, val color: Color, val click: () -> Unit)

@Composable
fun SoulsShortcuts(vm: VaultViewModel, customize:()->Unit, join: () -> Unit) {
    val local=SoulsLocal(vm.prefs)
    val mode=local.bar("shortcuts")
    val primary=MaterialTheme.colorScheme.primary
    val me = SoulsState.me
    val actions = listOf(
        Action("Themes", Icons.Rounded.Palette, Color(0xFF8750DD)) { customize() },
        Action("Saved", Icons.Rounded.Bookmark, Color(0xFF1879D8)) {
            if (me == null) vm.say("Still connecting") else vm.launchSafe {
                val id = SoulsRepo.savedChat(me)
                vm.soulsOpen(SRoute.Room(id))
            }
        },
        Action("New group", Icons.Rounded.Groups, Color(0xFF07867A)) { vm.soulsOpen(SRoute.NewRoom(false)) },
        Action("Channel", Icons.Rounded.Campaign, Color(0xFFDE5B28)) { vm.soulsOpen(SRoute.NewRoom(true)) },
        Action("My ID", Icons.Rounded.QrCode2, Color(0xFFCA3972)) { vm.soulsOpen(SRoute.MyProfile) },
        Action("Join", Icons.Rounded.Link, Color(0xFF4865C6), join),
        Action("Archive", Icons.Rounded.Archive, Color(0xFF486579)) { vm.soulsOpen(SRoute.Archived) }
    )
    LazyRow(Modifier.fillMaxWidth(),contentPadding=PaddingValues(horizontal=12.dp,vertical=6.dp),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
        items(actions.filter { local.enabled("action."+it.title) }) { a ->
            val hue = if(mode=="Theme") primary else a.color
            Column(Modifier.width(66.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick=a.click).padding(vertical=5.dp),
                horizontalAlignment=Alignment.CenterHorizontally) {
                Box(Modifier.size(40.dp).clip(if(mode=="Round") RoundedCornerShape(50) else RoundedCornerShape(14.dp)).background(if(mode=="Plain") SolidColor(Color.Transparent) else Brush.linearGradient(listOf(lerp(hue,Color.White,.24f),hue))),
                    contentAlignment=Alignment.Center) { Icon(a.icon,null,tint=if(mode=="Plain") hue else if(hue.luminance()>.26f) Color.Black else Color.White,modifier=Modifier.size(23.dp)) }
                Text(if (a.title=="My ID") "Soul ID" else a.title,Modifier.padding(top=4.dp),fontSize=11.sp,fontWeight=FontWeight.SemiBold,maxLines=1)
            }
        }
    }
}

private val looks = listOf("glass_teal" to "Sea glass","prismglass_violet" to "Prism","sorbet_coral" to "Apricot",
    "aurora_mint" to "Aurora","galaxy_lavender" to "Galaxy","candy_rose" to "Candy",
    "deepsea_ocean" to "Abyss","macaron_peach" to "Peach","frost_gold" to "Gold night","cloud_indigo" to "Cloud")
private val inks = mapOf("Teal" to Color(0xFF00776D),"Ocean" to Color(0xFF145BC4),"Berry" to Color(0xFFB11B64),
    "Violet" to Color(0xFF6942C5),"Coral" to Color(0xFFBD421F),"Pine" to Color(0xFF176446),"Ink" to Color(0xFF283548))

@Composable
fun messageInk(local: SoulsLocal, chatId: String? = null): Color {
    val common = local.prefs.custom("souls.ink","Theme")
    val key = if (chatId == null) common else local.prefs.custom("souls.ink.$chatId","Default").let { if(it=="Default") common else it }
    return inks[key] ?: MaterialTheme.colorScheme.primary
}

@Composable
fun InkPicker(local: SoulsLocal, chatId: String? = null) {
    val key = if(chatId==null) "souls.ink" else "souls.ink.$chatId"
    val options = (if(chatId==null) listOf("Theme") else listOf("Default","Theme")) + inks.keys
    val current = local.prefs.custom(key, options.first())
    LazyRow(contentPadding=PaddingValues(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        items(options) { name ->
            FilterChip(current==name,{local.prefs.saveCustom(key,name)},label={Text(name)},leadingIcon={
                Box(Modifier.size(14.dp).clip(RoundedCornerShape(50)).background(inks[name] ?: MaterialTheme.colorScheme.primary))
            })
        }
    }
}

@Composable
fun StylePreview(local: SoulsLocal, chatId: String? = null) {
    val ink = messageInk(local,chatId)
    Box(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=6.dp).clip(RoundedCornerShape(20.dp))) {
        ChatWallpaper(if(chatId==null) local.prefs.custom("souls.wall","doodle") else local.wallpaper(chatId),Modifier.matchParentSize())
        Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            listOf("Coffee at six?","See you there ☕").forEachIndexed { i,t ->
                Surface(Modifier.align(if(i==0) Alignment.Start else Alignment.End),shape=bubbleShape(local.bubble,i==1,true),
                    color=if(i==0) MaterialTheme.colorScheme.surface else ink,
                    contentColor=if(i==0) MaterialTheme.colorScheme.onSurface else if(ink.luminance()>.179f) Color.Black else Color.White) {
                    Text(t,Modifier.padding(horizontal=14.dp,vertical=9.dp),fontSize=textSizeFor(local.textSize))
                }
            }
        }
    }
}

@Composable
fun LookGallery(local: SoulsLocal, choose: (String)->Unit) {
    StylePreview(local)
    LazyRow(contentPadding=PaddingValues(horizontal=14.dp,vertical=6.dp), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        items(looks) { (id,title) ->
            val spec = remember(id) { ThemeEngine.byId(id) }
            val shape = RoundedCornerShape(16.dp)
            Column(Modifier.width(96.dp).clip(shape).background(Brush.linearGradient(spec.bg + spec.solid))
                .border(if(local.theme==id) 3.dp else 1.dp,spec.accent.copy(alpha=if(local.theme==id) 1f else .26f),shape)
                .clickable { choose(id) }.padding(10.dp)) {
                Row(horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                    listOf(spec.accent,spec.accent2).forEach { Box(Modifier.size(20.dp).clip(RoundedCornerShape(50)).background(it)) }
                }
                Text(title,color=if(spec.dark) Color.White else Color(0xFF182133),fontWeight=FontWeight.Bold,fontSize=12.sp,modifier=Modifier.padding(top=12.dp))
            }
        }
    }
}

@Composable
fun BarGallery(vm: VaultViewModel) {
    val prefs = vm.prefs
    val tabs = barTabsFrom(prefs.navTabs)
    val cfg = prefs.barConfig()
    Text("LinkBin navigation",Modifier.padding(horizontal=16.dp,vertical=6.dp),fontWeight=FontWeight.Bold)
    Text("Changes here apply across the app.",Modifier.padding(horizontal=16.dp),fontSize=12.sp)
    BarPreview(cfg,tabs,Modifier.fillMaxWidth().height(100.dp),"souls")
    LazyRow(contentPadding=PaddingValues(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        items(BarKit.presets.take(8)) { (name,style) -> FilterChip(cfg==style,{prefs.saveBar(style)},label={Text(name)}) }
    }
    Text("LinkSouls icon",Modifier.padding(horizontal=16.dp,vertical=8.dp),fontWeight=FontWeight.SemiBold)
    LazyRow(contentPadding=PaddingValues(horizontal=12.dp),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
        items(SoulsBarIcon.options) { (key,title) ->
            Column(Modifier.clip(RoundedCornerShape(16.dp)).background(if(SoulsBarIcon.style==key) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                .clickable { SoulsBarIcon.style=key; prefs.saveCustom("souls.mark",key) }.padding(10.dp), horizontalAlignment=Alignment.CenterHorizontally) {
                SoulMark(Modifier.size(38.dp),style=key,tile=true)
                Text(title,Modifier.padding(top=4.dp),fontSize=12.sp)
            }
        }
    }
    InfoRow(Icons.Rounded.Tune,"Bottom bar studio","Edit tabs, colours, icons, basket and layout") {
        SoulsNav.stack = emptyList()
        vm.page = com.blacklabs.datashelf.Page.NAVBAR
    }
}

@Composable
fun RoomFilters(selected: String, pick: (String)->Unit) {
    LazyRow(contentPadding=PaddingValues(horizontal=12.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        items(listOf("All","Starred","Photos","Videos","Files","Links","Voice","Music","Polls","Mine")) { k ->
            FilterChip(selected==k,{pick(k)},label={Text(k)})
        }
    }
}

@Composable
fun FolderEditor(local: SoulsLocal, uid: String, chatId: String? = null, close: () -> Unit) {
    val names = local.folders(uid)
    var draft by remember { mutableStateOf("") }
    var remove by remember { mutableStateOf<String?>(null) }
    val name = draft.trim()
    val unique = names.none { it.equals(name,true) }
    AlertDialog(onDismissRequest=close,title={Text("Chat folders")},text={
        Column {
            Text(if(chatId==null) "Organize chats on this device. Hold a conversation to add it to a folder."
                else "Select one or more folders for this conversation.",fontSize=13.sp)
            LazyColumn(Modifier.heightIn(max=224.dp)) {
                items(names,key={it}) { folder ->
                    val members = local.folderChats(uid,folder)
                    Row(Modifier.fillMaxWidth().then(if(chatId!=null) Modifier.clickable { local.toggleFolder(uid,folder,chatId) } else Modifier),
                        verticalAlignment=Alignment.CenterVertically) {
                        if(chatId!=null) Checkbox(chatId in members,null,Modifier.padding(end=10.dp))
                        Text(folder,Modifier.weight(1f).padding(vertical=12.dp))
                        if(chatId==null) {
                            Text(members.size.toString())
                            if(remove==folder) TextButton(onClick={local.removeFolder(uid,folder);remove=null}) { Text("Confirm") }
                            else IconButton(onClick={remove=folder}) { Icon(Icons.Rounded.DeleteOutline,"Remove folder") }
                        }
                    }
                }
            }
            if(remove!=null) Text("Only the folder will be removed. Chats stay in All.",fontSize=12.sp)
            OutlinedTextField(draft,{draft=it.replace(",","").take(22)},label={Text("New folder")},singleLine=true,isError=!unique)
            TextButton(enabled=name.isNotBlank() && unique,onClick={
                local.createFolder(uid,name)
                if(chatId!=null) local.toggleFolder(uid,name,chatId)
                draft=""
            }) { Text(if(chatId==null) "Create folder" else "Create and add chat") }
        }
    },confirmButton={TextButton(onClick=close) { Text("Done") }})
}
