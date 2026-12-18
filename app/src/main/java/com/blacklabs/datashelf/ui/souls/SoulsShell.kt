package com.blacklabs.datashelf.ui.souls

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.datashelf.VaultViewModel
import com.blacklabs.datashelf.souls.SoulsLocal
import com.blacklabs.datashelf.ui.nav.SoulMark
import com.blacklabs.datashelf.ui.theme.LocalLook

private data class Destination(val name:String,val icon:ImageVector,val alt:ImageVector,val color:Color)
private val destinations = listOf(
    Destination("Chats",Icons.Rounded.Forum,Icons.Rounded.ChatBubble,Color(0xFF00786E)),
    Destination("People",Icons.Rounded.People,Icons.Rounded.Contacts,Color(0xFF2F63CE)),
    Destination("Updates",Icons.Rounded.AutoAwesome,Icons.Rounded.Campaign,Color(0xFFD45319)),
    Destination("Customize",Icons.Rounded.Palette,Icons.Rounded.Tune,Color(0xFF7141C3)),
    Destination("Me",Icons.Rounded.Person,Icons.Rounded.AccountCircle,Color(0xFFC92B6B))
)
private val controlDefaults = mapOf("dock" to "Float","icons" to "Color","labels" to "All",
    "layout" to "Left", "rail" to "Tiles", "railNames" to "Show", "railSize" to "Normal",
    "frame" to "Auto", "portrait" to "Rounded", "radius" to "Soft", "sort" to "Newest",
    "header" to "Clear","shortcuts" to "Tiles","filters" to "Pills","input" to "Round",
    "order" to "Chats,People,Updates,Customize,Me","toolbar" to "Tint","title" to "Soul ID",
    "send" to "Circle","compose" to "Quick","symbol" to "Classic")
internal fun SoulsLocal.bar(part:String) = prefs.custom("souls.ui.$part",controlDefaults.getValue(part))
internal fun SoulsLocal.change(part:String,value:String) = prefs.saveCustom("souls.ui.$part",value)
private fun SoulsLocal.ordered() = (bar("order").split(',').mapNotNull { key -> destinations.find { it.name==key } } + destinations).distinctBy { it.name }

@Composable
internal fun barSurface(local: SoulsLocal, part:String): Color {
    val cs=MaterialTheme.colorScheme
    return when(local.bar(part)) {
        "Tint" -> cs.primaryContainer
        "Glass" -> cs.surface.copy(alpha=.68f)
        "Clear" -> Color.Transparent
        else -> cs.surface
    }
}

private val customColors = mapOf(
    "Ocean" to Color(0xFF215CC5), "Jade" to Color(0xFF007467), "Grape" to Color(0xFF7433B5),
    "Rose" to Color(0xFFC62861), "Flame" to Color(0xFFBD4308), "Slate" to Color(0xFF344765)
)
private val customIcons = mapOf(
    "Heart" to Icons.Rounded.Favorite, "Star" to Icons.Rounded.Star, "Spark" to Icons.Rounded.AutoAwesome,
    "Group" to Icons.Rounded.Groups, "Chat" to Icons.Rounded.Forum, "Bell" to Icons.Rounded.Notifications,
    "Brush" to Icons.Rounded.Palette, "Sliders" to Icons.Rounded.Tune, "Profile" to Icons.Rounded.AccountCircle,
    "Photo" to Icons.Rounded.PhotoLibrary, "News" to Icons.Rounded.Campaign, "Book" to Icons.Rounded.Contacts
)

@Composable
fun IconEditor(local:SoulsLocal) {
    var selected by remember {mutableStateOf("Chats")}
    val p=local.prefs
    val glyph="souls.ui.glyph.$selected"
    val hue="souls.ui.hue.$selected"
    Text("LinkSouls tab icons",Modifier.padding(14.dp),fontWeight=FontWeight.Bold)
    Dock(local,selected) { selected=it }
    Choices(local,"Icon bubble","frame","Auto","Pill","Circle","Soft","Square","Plain")
    Text("Tap a preview tab to edit it. Editing $selected",Modifier.padding(horizontal=14.dp),fontSize=13.sp)
    LazyRow(contentPadding=PaddingValues(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        items(listOf("Auto")+customIcons.keys) { name ->
            FilterChip(p.custom(glyph,"Auto")==name,{p.saveCustom(glyph,name)},label={Text(name)},leadingIcon={
                customIcons[name]?.let { Icon(it,null,Modifier.size(18.dp)) }
            })
        }
    }
    LazyRow(contentPadding=PaddingValues(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        items(listOf("Auto")+customColors.keys) { name ->
            FilterChip(p.custom(hue,"Auto")==name,{p.saveCustom(hue,name)},label={Text(name)},leadingIcon={
                customColors[name]?.let { Box(Modifier.size(15.dp).clip(CircleShape).background(it)) }
            })
        }
    }
}

@Composable
private fun Dock(local:SoulsLocal, selected:String, pick:(String)->Unit) {
    val look=LocalLook.current
    val cs=MaterialTheme.colorScheme
    val mode=local.bar("dock")
    val dark=mode=="Night"
    val flat=mode=="Flat"
    val symbols=local.bar("icons")
    val labels=local.bar("labels")
    val alternate=local.bar("symbol")=="Alternate"
    val shape=when(mode) {
        "Capsule" -> RoundedCornerShape(50)
        "Square" -> RoundedCornerShape(12.dp)
        "Flat" -> RectangleShape
        else -> RoundedCornerShape(25.dp)
    }
    val back=when(mode) {
        "Night" -> Color(0xFF172038)
        "Glass" -> cs.surface.copy(alpha=.76f)
        "Tint" -> cs.primaryContainer
        else -> cs.surface
    }
    val onBack=if(dark) Color.White else if(mode=="Tint") cs.onPrimaryContainer else cs.onSurface
    val unread=SoulsState.uid?.let { uid -> SoulsState.chats.orEmpty().count {
        !local.isMuted(it.id) && !local.isArchived(it.id) && !(it.isDirect && local.isBlocked(it.other(uid))) && it.unread(uid)>0
    }} ?: 0
    Surface(Modifier.fillMaxWidth().padding(horizontal=if(flat) 0.dp else 10.dp,vertical=if(flat) 0.dp else 7.dp),
        color=back, shape=shape,shadowElevation=if(flat) 1.dp else 7.dp) {
        Row(Modifier.fillMaxWidth().padding(horizontal=if(mode=="Capsule") 10.dp else 4.dp,vertical=5.dp)) {
            local.ordered().forEach { dest ->
                val active=selected==dest.name
                val overrideIcon=customIcons[local.prefs.custom("souls.ui.glyph.${dest.name}","Auto")]
                val color=customColors[local.prefs.custom("souls.ui.hue.${dest.name}","Auto")] ?: when(symbols) {
                    "Theme" -> look.accent
                    "Mono" -> onBack
                    else -> dest.color
                }
                val ink=if(dark || look.dark) lerp(color,Color.White,.35f) else color
                val frame=local.bar("frame")
                val solid=frame!="Plain" && (active || symbols=="Tiles")
                val bubble=when(frame) {
                    "Square" -> RoundedCornerShape(5.dp)
                    "Soft" -> RoundedCornerShape(12.dp)
                    "Auto" -> if(symbols=="Tiles") RoundedCornerShape(11.dp) else CircleShape
                    else -> CircleShape
                }
                val tint=if(active && frame=="Plain") look.accent else if(solid) { if(color.luminance()>.179f) Color.Black else Color.White } else ink
                Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).clickable { pick(dest.name) }.padding(vertical=3.dp),
                    horizontalAlignment=Alignment.CenterHorizontally) {
                    Box(contentAlignment=Alignment.Center) {
                        Box(Modifier.size(if(active && frame!="Circle") 46.dp else 32.dp,32.dp).clip(bubble)
                            .background(if(solid) color else Color.Transparent),contentAlignment=Alignment.Center) {
                            if(overrideIcon!=null) Icon(overrideIcon,dest.name,Modifier.size(22.dp),tint=tint)
                            else if(dest.name=="Chats" && !alternate) Icon(Icons.Rounded.ChatBubbleOutline,"Chats",Modifier.size(22.dp),tint=tint)
                            else Icon(if(alternate) dest.alt else dest.icon,dest.name,Modifier.size(22.dp),tint=tint)
                        }
                        if(dest.name=="Chats" && unread>0 && local.enabled("badge")) Box(Modifier.align(Alignment.TopEnd).offset(4.dp,(-2).dp)
                            .clip(CircleShape).background(Color(0xFFCB2953)).padding(horizontal=4.dp)) {
                            Text(if(unread>99) "99+" else unread.toString(),color=Color.White,fontSize=10.sp,lineHeight=14.sp)
                        }
                    }
                    if(labels=="All" || (labels=="Active" && active)) Text(dest.name,fontSize=10.sp,lineHeight=14.sp,
                        fontWeight=if(active) FontWeight.Bold else FontWeight.Medium,color=onBack.copy(alpha=if(active) 1f else .76f),
                        maxLines=1,overflow=TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun SoulsShell(vm:VaultViewModel,active:String,pick:(String)->Unit,exit:()->Unit) {
    val local=remember(vm){ SoulsLocal(vm.prefs) }
    val home={pick("Chats")}
    BackHandler(enabled=vm.page==null || SoulsNav.stack.isEmpty()) { if(active=="Chats") exit() else home() }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (active!="Customize" && active!="Chats" && SoulsState.me==null) {
                Column(Modifier.fillMaxSize().statusBarsPadding()) {
                    if (SetupNotices(vm)) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).padding(28.dp))
                }
            } else when(active) {
                "People" -> NewMessage(vm,home)
                "Updates" -> Updates(vm,local,home)
                "Customize" -> SoulsSettings(vm,home)
                "Me" -> MyProfile(vm,home)
                else -> Box(Modifier.fillMaxSize().statusBarsPadding()) {
                    SoulsHome(vm,PaddingValues(0.dp),exit=exit,customize={pick("Customize")})
                }
            }
        }
        Box(Modifier.navigationBarsPadding()) { Dock(local,active,pick) }
    }
}

@Composable
private fun Updates(vm:VaultViewModel,local:SoulsLocal,back:()->Unit) {
    var add by remember { mutableStateOf(false) }
    var join by remember { mutableStateOf(false) }
    val channels=SoulsState.chats.orEmpty().filter { it.isChannel && !local.isArchived(it.id) }.sortedByDescending { it.lastAt }
    Column(Modifier.fillMaxSize()) {
        SoulsTopBar("Updates","Stories and channels",onBack=back)
        LazyColumn(Modifier.fillMaxSize()) {
            item { StoriesRow(vm) }
            item {
                SoulsCard {
                    ActionRow(Icons.Rounded.AddCircle,"Add a story") { add=true }
                    ActionRow(Icons.Rounded.Campaign,"Create a channel") { vm.soulsOpen(SRoute.NewRoom(true)) }
                    ActionRow(Icons.Rounded.Link,"Join by invite code") { join=true }
                }
                Text("My channels",Modifier.padding(16.dp),fontSize=18.sp,fontWeight=FontWeight.Bold)
            }
            if(channels.isEmpty()) item { Text("Channels you join will appear here.",Modifier.padding(horizontal=16.dp)) }
            items(channels,key={it.id}) { ChatRow(vm,it,local) }
        }
    }
    if(add) StoryComposer(vm) {add=false}
    if(join) JoinDialog(vm) {join=false}
}

@Composable
internal fun Choices(local:SoulsLocal, title:String, key:String, vararg choices:String) {
    Text(title,Modifier.padding(start=16.dp,top=10.dp),fontSize=14.sp,fontWeight=FontWeight.SemiBold)
    LazyRow(contentPadding=PaddingValues(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        items(choices.toList()) { value -> FilterChip(local.bar(key)==value,{local.change(key,value)}, label={Text(value)}) }
    }
}

private val dockLooks = listOf(
    listOf("B1 · Float", "Float","Color","All","Auto"),
    listOf("B2 · Colour tiles", "Square","Tiles","All","Soft"),
    listOf("B3 · Capsule", "Capsule","Theme","Active","Circle"),
    listOf("B4 · Midnight", "Night","Color","All","Circle"),
    listOf("B5 · Iris", "Tint","Theme","All","Soft"),
    listOf("B6 · Minimal", "Flat","Mono","Hidden","Plain")
)
private val sideLooks = listOf(
    listOf("S1 · Tiles","Left","Tiles","Show","Normal"),
    listOf("S2 · Circles","Left","Round","Show","Normal"),
    listOf("S3 · Slim","Left","Plain","Hide","Slim"),
    listOf("S4 · Theme","Left","Theme","Show","Wide"),
    listOf("S5 · Right","Right","Tiles","Show","Normal"),
    listOf("S6 · Simple","Left","Plain","Show","Normal")
)

@Composable
internal fun NavigationLooks(local: SoulsLocal, sidebar: Boolean) {
    val keys = if(sidebar) listOf("layout","rail","railNames","railSize") else listOf("dock","icons","labels","frame")
    Text(if(sidebar) "Sidebar presets" else "Bottom bar presets",Modifier.padding(start=16.dp,top=10.dp),fontWeight=FontWeight.SemiBold)
    LazyRow(contentPadding=PaddingValues(horizontal=14.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        items(if(sidebar) sideLooks else dockLooks) { row ->
            FilterChip(keys.indices.all { local.bar(keys[it])==row[it+1] },
                { keys.forEachIndexed { i,k -> local.change(k,row[i+1]) } },
                label={Text(row.first())})
        }
    }
}

@Composable
fun ShellControls(local:SoulsLocal) {
    var section by remember { mutableStateOf("Navigation") }
    var demo by remember { mutableStateOf("Customize") }
    LazyRow(contentPadding=PaddingValues(horizontal=12.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        items(listOf("Navigation","Header","Shortcuts","Chat bar")) { label ->
            FilterChip(section==label,{section=label},label={Text(label)})
        }
    }
    SoulsCard {
        when(section) {
            "Navigation" -> {
                Dock(local,demo) {demo=it}
                NavigationLooks(local,false)
                NavigationLooks(local,true)
                Choices(local,"Bottom bar","dock","Float","Capsule","Glass","Tint","Square","Flat","Night")
                Choices(local,"Icon colour","icons","Color","Theme","Tiles","Mono")
                Choices(local,"Symbols","symbol","Classic","Alternate")
                Choices(local,"Tab names","labels","All","Active","Hidden")
                SwitchRow("Unread badge","Counts unmuted chats",local.enabled("badge")) {local.show("badge",it)}
                Text("Reorder tabs",Modifier.padding(horizontal=16.dp),fontWeight=FontWeight.Bold)
                val order=local.ordered()
                order.forEachIndexed { i,d ->
                    fun move(to:Int) {
                        val next=order.toMutableList()
                        next.add(to,next.removeAt(i))
                        local.change("order",next.joinToString(","){it.name})
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal=14.dp),verticalAlignment=Alignment.CenterVertically) {
                        Icon(d.icon,null,tint=d.color)
                        Text(d.name,Modifier.weight(1f).padding(start=12.dp))
                        IconButton(onClick={move(i-1)},enabled=i>0) {Icon(Icons.Rounded.ArrowUpward,"Move earlier")}
                        IconButton(onClick={move(i+1)},enabled=i<order.lastIndex) {Icon(Icons.Rounded.ArrowDownward,"Move later")}
                    }
                }
            }
            "Header" -> {
                Choices(local,"Chat list header","header","Glass","Tint","Solid","Clear")
                Choices(local,"Subtitle","title","Soul ID","Name","Unread","Hidden")
                Choices(local,"Conversation header","toolbar","Tint","Solid","Glass")
                SwitchRow("Show profile photo",null,local.enabled("avatar")) {local.show("avatar",it)}
            }
            "Shortcuts" -> {
                Choices(local,"Action icons","shortcuts","Tiles","Round","Theme","Plain")
                Choices(local,"Folder position","layout","Left","Right","Top")
                Choices(local,"Top filters","filters","Pills","Squares","Tabs")
                SwitchRow("Show shortcuts",null,local.enabled("actions")) {local.show("actions",it)}
                SwitchRow("Show stories in Chats","Always available in Updates",local.enabled("stories")) {local.show("stories",it)}
                Text("Visible actions",Modifier.padding(16.dp),fontWeight=FontWeight.Bold)
                listOf("Themes","Saved","New group","Channel","My ID","Join","Archive").forEach { key ->
                    SwitchRow(if(key=="My ID") "My Soul ID" else key,null,local.enabled("action.$key")) {local.show("action.$key",it)}
                }
            }
            else -> {
                Choices(local,"Message box","input","Round","Soft","Square")
                Choices(local,"Send and voice buttons","send","Circle","Tile","Petal")
                Choices(local,"Composer shortcuts","compose","Quick","Minimal")
                Text("Quick adds replies, camera, photos, files and polls above the keyboard.",Modifier.padding(14.dp),fontSize=13.sp)
            }
        }
        TextButton(onClick={local.prefs.clearCustom("souls.ui.");local.prefs.clearCustom("souls.show.")},modifier=Modifier.padding(horizontal=8.dp)) {Text("Reset LinkSouls bars")}
    }
}

@Composable
fun ComposeTools(replies:()->Unit, camera:()->Unit, photos:()->Unit, files:()->Unit, poll:()->Unit) {
    LazyRow(contentPadding=PaddingValues(horizontal=10.dp),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        items(listOf("Replies" to replies,"Camera" to camera,"Photos" to photos,"Files" to files,"Poll" to poll)) { (label,action) ->
            TextButton(onClick=action) {Text(label,fontSize=13.sp)}
        }
    }
}

fun SoulsLocal.sendShape() = when(bar("send")) {
    "Tile" -> RoundedCornerShape(13.dp)
    "Petal" -> RoundedCornerShape(50,50,12,50)
    else -> RoundedCornerShape(50)
}
