package com.blacklabs.datashelf.ui.souls

import com.blacklabs.datashelf.ui.common.Icon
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
internal val SoulsLocal.mint get() = theme=="suite3"
private val mintBars=mapOf("dock" to "Capsule","frame" to "Plain","portrait" to "Circle",
    "layout" to "Top","toolbar" to "Clear","compose" to "Minimal","title" to "Hidden",
    "filters" to "Menu","icons" to "Color","header" to "Clear","input" to "Round","send" to "Circle",
    "labels" to "All","symbol" to "Classic")
internal fun SoulsLocal.bar(part:String) = prefs.custom("souls.ui.$part",
    (if(mint) mintBars[part] else null) ?: controlDefaults.getValue(part))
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
    val flat=mode=="Flat" || mode=="Line"
    val island=mode=="Island"
    val ribbon=mode=="Ribbon"
    val symbols=local.bar("icons")
    val labels=local.bar("labels")
    val alternate=local.bar("symbol")=="Alternate"
    val shape=when(mode) {
        "Island","Capsule" -> RoundedCornerShape(50)
        "Line" -> RectangleShape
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
            local.ordered().filter { !local.mint || it.name!="Me" }.forEach { dest ->
                val active=selected==dest.name
                val overrideIcon=customIcons[local.prefs.custom("souls.ui.glyph.${dest.name}","Auto")]
                val color=customColors[local.prefs.custom("souls.ui.hue.${dest.name}","Auto")] ?: when(symbols) {
                    "Theme" -> look.accent
                    "Mono" -> onBack
                    else -> dest.color
                }
                val ink=if(dark || look.dark) lerp(color,Color.White,.35f) else color
                val frame=local.bar("frame")
                val solid=!island && !ribbon && mode!="Line" && frame!="Plain" && (active || symbols=="Tiles")
                val bubble=when(frame) {
                    "Square" -> RoundedCornerShape(5.dp)
                    "Soft" -> RoundedCornerShape(12.dp)
                    "Auto" -> if(symbols=="Tiles") RoundedCornerShape(11.dp) else CircleShape
                    else -> CircleShape
                }
                val tint=if(active && island) cs.onPrimary else if(active && (ribbon || mode=="Line" || frame=="Plain")) look.accent else if(solid) { if(color.luminance()>.179f) Color.Black else Color.White } else ink
                Column(Modifier.weight(if(island && active) 2.3f else 1f).clip(RoundedCornerShape(if(island) 32.dp else 15.dp)).background(when {
                    active && island -> cs.primary
                    active && ribbon -> cs.primaryContainer
                    else -> Color.Transparent
                }).clickable { pick(dest.name) }.padding(vertical=5.dp),
                    horizontalAlignment=Alignment.CenterHorizontally) {
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center) {
                    Box(contentAlignment=Alignment.Center) {
                        Box(Modifier.size(if(active && frame!="Circle" && !island) 46.dp else 32.dp,36.dp).clip(bubble)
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
                    if(island && active && labels!="Hidden") Text(dest.name,color=cs.onPrimary,fontSize=11.sp,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.padding(end=6.dp))
                    }
                    if(mode=="Line" && !local.mint) Box(Modifier.size(26.dp,3.dp).background(if(active) cs.primary else Color.Transparent))
                    if(!island && (labels=="All" || (labels=="Active" && active))) Text(if(local.mint) when(dest.name) { "People"->"Friends"; "Customize"->"Settings"; else->dest.name } else dest.name,fontSize=if(local.mint) 11.sp else 10.sp,lineHeight=14.sp,
                        fontWeight=if(active) FontWeight.Bold else FontWeight.Medium,color=onBack.copy(alpha=if(active) 1f else .76f),
                        maxLines=1,overflow=TextOverflow.Ellipsis)
                    if(local.mint) Box(Modifier.padding(top=3.dp).size(36.dp,3.dp).clip(CircleShape).background(if(active) cs.primary else Color.Transparent))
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
        Row(Modifier.fillMaxWidth().navigationBarsPadding(), verticalAlignment=Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Dock(local,active,pick) }
            if(local.mint && active=="Chats" && SoulsState.me!=null && SoulsState.uid!=null) {
                IconButton(onClick={vm.soulsOpen(SRoute.Contacts)},modifier=Modifier.padding(end=10.dp).size(52.dp)
                    .clip(CircleShape).background(MaterialTheme.colorScheme.primary)) {
                    Icon(Icons.Rounded.Edit,"New message",Modifier.size(25.dp),Color.White)
                }
            }
        }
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
                Choices(local,"Bottom bar","dock","Island","Ribbon","Line","Float","Capsule","Glass","Tint","Square","Flat","Night")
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
            AssistChip(onClick=action,label={Text(label,fontSize=12.sp)},leadingIcon={
                Icon(when(label) {"Replies"->Icons.Rounded.Forum;"Camera"->Icons.Rounded.CameraAlt;"Photos"->Icons.Rounded.PhotoLibrary;"Files"->Icons.Rounded.Folder;else->Icons.Rounded.Poll},null,Modifier.size(17.dp))
            })
        }
    }
}

fun SoulsLocal.sendShape() = when(bar("send")) {
    "Tile" -> RoundedCornerShape(13.dp)
    "Petal" -> RoundedCornerShape(50,50,12,50)
    else -> RoundedCornerShape(50)
}

internal data class Suite(val title:String,val color:Color,val paper:Color,val detail:String,val dock:String,val ink:String)
internal val suites=listOf(
    Suite("Lagoon",Color(0xFF006D65),Color(0xFFF1FAF8),"Story strip, full-width chats and a floating active tab","Island","Teal"),
    Suite("Blossom",Color(0xFFAB245A),Color(0xFFFFF4F7),"Rounded cards, pastel tabs and a quick attachment tray","Ribbon","Berry"),
    Suite("Ledger",Color(0xFF244A93),Color(0xFFF2F5FC),"Slim folders, compact rows and an underline bar","Line","Ocean"),
    Suite("P1 Mint",Color(0xFF00796F),Color(0xFFF0FCF8),"Leaf wallpaper, round portraits, a floating dock and teal messages","Capsule","Theme")
)
private fun SoulsLocal.applySuite(i:Int) {
    val s=suites[i]
    theme="suite"+i
    prefs.saveCustom("souls.paper.home","")
    if(i==3) {
        mintBars.forEach { (key,value) -> change(key,value) }
        listStyle="comfy"
        bubble="tail"
        prefs.saveCustom("souls.paper.home","Mint leaves")
        prefs.saveCustom("souls.ink","Theme")
        setWallpaper(null,"mint leaves")
        show("actions",false)
        show("stories",false)
        show("avatar",false)
        show("search",true)
        return
    }
    listStyle=listOf("comfy","cards","compact")[i]
    fun set(key:String,a:String,b:String,c:String) = change(key,listOf(a,b,c)[i])
    change("dock",s.dock)
    change("icons","Theme")
    change("frame","Plain")
    change("labels","All")
    set("symbol","Classic","Alternate","Classic")
    set("layout","Top","Top","Left")
    set("filters","Tabs","Pills","Squares")
    change("rail","Plain");change("railSize","Slim");change("railNames","Hide")
    set("portrait","Circle","Rounded","Square")
    set("radius","Soft","Round","Square")
    set("header","Solid","Clear","Tint")
    set("title","Unread","Name","Soul ID")
    set("toolbar","Solid","Glass","Tint")
    set("compose","Minimal","Quick","Minimal")
    set("input","Round","Soft","Square")
    set("send","Circle","Petal","Tile")
    show("stories",i==0);show("actions",false);show("avatar",i!=2);show("search",true)
    bubble=listOf("round","pill","square")[i]
    prefs.saveCustom("souls.ink",s.ink)
    setWallpaper(null,"plain")
}
@Composable
internal fun SuitePicker(local:SoulsLocal) {
    Text("Choose a LinkSouls layout",Modifier.padding(16.dp),style=MaterialTheme.typography.titleLarge)
    Text("Applies to the inbox, navigation and chats. Individual chat wallpapers and colours stay in place.",Modifier.padding(horizontal=16.dp),style=MaterialTheme.typography.bodySmall)
    listOf(3,0,1,2).forEach { i ->
        val s=suites[i]
        val active=local.theme=="suite"+i
        Surface(onClick={local.applySuite(i)},modifier=Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=6.dp),
            shape=RoundedCornerShape(22.dp),color=s.paper,contentColor=Color(0xFF192836),
            border=BorderStroke(if(active) 2.dp else 1.dp,s.color.copy(alpha=if(active) 1f else .18f))) {
            Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                Text(s.title+if(active) "  ✓" else "",fontWeight=FontWeight.Bold,color=s.color)
                Text(s.detail,fontSize=13.sp,lineHeight=18.sp)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    if(i==2) Column(Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White).padding(4.dp)) {
                        listOf(Icons.Rounded.Forum,Icons.Rounded.Folder,Icons.Rounded.People).forEach {Icon(it,null,Modifier.size(17.dp),s.color)}
                    }
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        listOf("Sam","Jamie").forEach { name ->
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if(i==1)Color.White else Color.Transparent).padding(4.dp),verticalAlignment=Alignment.CenterVertically) {
                                Box(Modifier.size(18.dp).clip(if(i==0 || i==3) CircleShape else RoundedCornerShape(4.dp)).background(s.color.copy(alpha=.22f)))
                                Text(name,Modifier.padding(start=5.dp),fontSize=12.sp)
                            }
                        }
                    }
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                        Text("Coffee?",Modifier.clip(RoundedCornerShape(12.dp)).background(Color.White).padding(7.dp),fontSize=12.sp)
                        Text("At five",Modifier.align(Alignment.End).clip(RoundedCornerShape(if(i==2)4.dp else 16.dp)).background(s.color).padding(7.dp),color=Color.White,fontSize=12.sp)
                    }
                }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(if(i==2)0.dp else 18.dp)).background(Color.White).padding(6.dp),horizontalArrangement=Arrangement.SpaceAround) {
                    destinations.forEachIndexed { n,d ->
                        Row(Modifier.clip(RoundedCornerShape(14.dp)).background(if(n==0 && i<2) s.color else Color.Transparent).padding(4.dp)) {
                            Icon(if(i==1)d.alt else d.icon,null,Modifier.size(17.dp),if(n==0 && i<2)Color.White else s.color)
                            if(i==0 && n==0) Text(" Chats",color=Color.White,fontSize=11.sp,lineHeight=16.sp)
                        }
                    }
                }
            }
        }
    }
    StylePreview(local)
}
