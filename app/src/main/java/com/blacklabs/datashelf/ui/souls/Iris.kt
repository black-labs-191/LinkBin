package com.blacklabs.datashelf.ui.souls

import com.blacklabs.datashelf.ui.common.Icon
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blacklabs.datashelf.souls.SoulsLocal

private val hues = listOf(0xFF008477,0xFF346ADD,0xFFD05C1B,0xFF8046C4,0xFFC63771,0xFF206DAA,0xFF167765)
private val builtins = listOf("all" to "All","unread" to "Unread","channels" to "Channels",
    "saved" to "Saved","new" to "New","favorites" to "Favorites","personal" to "Personal",
    "groups" to "Groups","drafts" to "Drafts","pinned" to "Pinned","muted" to "Muted")

internal fun inboxFilters(local:SoulsLocal,folders:List<String>) =
    (builtins.take(2)+folders.map { "list:$it" to it }+builtins.drop(2))
        .filter { (k,_) -> k=="all" || k.startsWith("list:") || local.enabled("filter.$k") }

@Composable
internal fun InboxRail(local:SoulsLocal,entries:List<Pair<String,String>>,filter:String,pick:(String)->Unit) {
    val cs=MaterialTheme.colorScheme
    val style=local.bar("rail")
    val names=local.bar("railNames")=="Show"
    val width=when(local.bar("railSize")) { "Slim"->58; "Wide"->90; else->72 }
    LazyColumn(Modifier.padding(horizontal=6.dp,vertical=4.dp).width(width.dp).fillMaxHeight()
        .clip(RoundedCornerShape(24.dp)).background(cs.surface),contentPadding=PaddingValues(vertical=5.dp)) {
        itemsIndexed(entries,key={_,e->e.first}) { i,(key,name) ->
            val icon=when(key) {
                "all"->Icons.Rounded.ChatBubbleOutline
                "unread"->Icons.Rounded.Menu
                "channels"->Icons.Rounded.Campaign
                "saved"->Icons.Rounded.Bookmark
                "new"->Icons.Rounded.Add
                "favorites"->Icons.Rounded.Star
                "personal"->Icons.Rounded.Person
                "groups"->Icons.Rounded.Groups
                "drafts"->Icons.Rounded.Edit
                "pinned"->Icons.Rounded.PushPin
                "muted"->Icons.Rounded.VolumeOff
                else->if(name=="Family") Icons.Rounded.People else Icons.Rounded.Folder
            }
            val color=if(style=="Theme") cs.primary else Color(hues[i%hues.size])
            Box(Modifier.fillMaxWidth().clickable {pick(key)}.padding(vertical=7.dp),contentAlignment=Alignment.Center) {
                if(key==filter) Box(Modifier.align(Alignment.CenterStart).size(4.dp,32.dp)
                    .clip(RoundedCornerShape(2.dp)).background(cs.primary))
                Column(horizontalAlignment=Alignment.CenterHorizontally) {
                    Box(Modifier.size(38.dp).clip(RoundedCornerShape(if(style=="Round") 50 else 32))
                        .background(if(style=="Plain") Color.Transparent else color),contentAlignment=Alignment.Center) {
                        Icon(icon,name,Modifier.size(21.dp),if(style=="Plain") color else if(style=="Theme") cs.onPrimary else Color.White)
                    }
                    if(names) Text(name,Modifier.padding(top=3.dp),fontSize=11.sp,lineHeight=14.sp,
                        color=if(key==filter) cs.primary else cs.onSurface,fontWeight=FontWeight.SemiBold,
                        maxLines=1,overflow=TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
internal fun InboxControls(local:SoulsLocal) {
    val uid=SoulsState.uid
    var edit by remember { mutableStateOf(false) }
    if(edit && uid!=null) FolderEditor(local,uid) { edit=false }
    Text("Chats homepage",Modifier.padding(16.dp),fontWeight=FontWeight.Bold)
    WallpaperPicker(local)
    SoulsCard {
        TextButton(onClick={
            local.theme="iris"
            local.prefs.clearCustom("souls.paper.")
            local.listStyle="cards"
            listOf("layout","rail","railSize","railNames","portrait","radius","sort","header","title").forEach {
                local.prefs.clearCustom("souls.ui.$it")
            }
            local.prefs.clearCustom("souls.show.filter.")
            listOf("stories","avatar","actions").forEach {local.show(it,false)}
            listOf("search","previewText","time","online").forEach {local.show(it,true)}
        }) { Text("Restore Iris homepage and theme") }
        NavigationLooks(local,true)
        Choices(local,"Folders","layout","Left","Right","Top")
        if(local.bar("layout")=="Top") {
            if(local.mint) Choices(local,"Filters","filters","Menu","Pills","Squares","Tabs")
            else Choices(local,"Filters","filters","Pills","Squares","Tabs")
        }
        else {
            Choices(local,"Sidebar icons","rail","Tiles","Round","Theme","Plain")
            Choices(local,"Sidebar width","railSize","Slim","Normal","Wide")
            Choices(local,"Folder labels","railNames","Show","Hide")
        }
        if(uid!=null) TextButton(onClick={edit=true}) { Text("Manage chat folders") }
        Text("Visible filters",fontWeight=FontWeight.Bold)
        LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            items(builtins.drop(1)) { (key,name) ->
                val on=local.enabled("filter.$key")
                FilterChip(on,{local.show("filter.$key",!on)},label={Text(name)})
            }
        }
    }
    SoulsCard {
        Text("Conversations",fontWeight=FontWeight.Bold)
        LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            items(listOf("cards" to "Cards","comfy" to "Two lines","compact" to "Compact")) { (key,name) ->
                FilterChip(local.listStyle==key,{local.listStyle=key},label={Text(name)})
            }
        }
        Choices(local,"Card corners","radius","Soft","Square","Round")
        Choices(local,"Avatars","portrait","Rounded","Circle","Square","Hidden")
        Choices(local,"Sort after pins","sort","Newest","Unread","Name")
        listOf("search" to "Search bar","stories" to "Stories","actions" to "Shortcuts",
            "avatar" to "Header photo","online" to "Online dots","previewText" to "Message previews","time" to "Timestamps").forEach { (k,n) ->
            SwitchRow(n,null,local.enabled(k)) {local.show(k,it)}
        }
    }
}
