package com.blacklabs.datashelf.ui.souls

import com.blacklabs.datashelf.ui.common.Icon
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.blacklabs.datashelf.VaultViewModel
import com.blacklabs.datashelf.souls.*

@Composable
internal fun SelectionBar(vm:VaultViewModel, local:SoulsLocal, chats:List<SoulChat>, all:List<SoulChat>,
                         select:(Set<String>)->Unit) {
    val ctx=LocalContext.current
    val ids=chats.map { it.id }
    val one=chats.singleOrNull()
    val uid=SoulsState.uid ?: return
    var menu by remember { mutableStateOf(false) }
    var folder by remember(ids) { mutableStateOf(false) }
    var confirm by remember(ids) { mutableStateOf(false) }
    fun done() { menu=false; select(emptySet()) }
    fun applyToChats(test:(String)->Boolean,toggle:(String)->Boolean) {
        val target=!ids.all(test)
        ids.filter { test(it)!=target }.forEach { toggle(it) }
        done()
    }
    BackHandler { done() }
    val pinned=ids.all(local::isPinned)
    val muted=ids.all(local::isMuted)
    val archived=ids.all(local::isArchived)
    val locked=ids.all(local::isLocked)
    Surface(color=MaterialTheme.colorScheme.primaryContainer) {
        Row(Modifier.fillMaxWidth().heightIn(min=60.dp),verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick={done()}) { Icon(Icons.Rounded.Close,"Cancel selection") }
            Text(ids.size.toString(),Modifier.weight(1f),fontWeight=FontWeight.Bold)
            IconButton(onClick={applyToChats(local::isPinned,local::togglePin)}) {
                Icon(Icons.Rounded.PushPin,if(pinned) "Unpin" else "Pin",tint=if(pinned) MaterialTheme.colorScheme.primary else LocalContentColor.current)
            }
            IconButton(onClick={applyToChats(local::isMuted,local::toggleMute)}) {
                Icon(if(muted) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,if(muted) "Unmute" else "Mute")
            }
            IconButton(onClick={applyToChats(local::isArchived,local::toggleArchive)}) {
                Icon(if(archived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,if(archived) "Unarchive" else "Archive")
            }
            Box {
                IconButton(onClick={menu=true}) { Icon(Icons.Rounded.MoreVert,"More actions") }
                DropdownMenu(menu,{menu=false}) {
                    DropdownMenuItem({Text("Select all in view")},{menu=false;select(all.map {it.id}.toSet())})
                    DropdownMenuItem({Text(if(ids.all(local::favorite)) "Remove from favorites" else "Add to favorites")},
                        {applyToChats(local::favorite,local::flipFavorite)})
                    if(chats.any {it.unread(uid)>0}) DropdownMenuItem({Text("Mark as read")},{
                        chats.filter {it.unread(uid)>0}.forEach {c->vm.launchSafe {SoulsRepo.markRead(c,local.receipts)}}
                        done()
                    })
                    if(one!=null) DropdownMenuItem({Text("Chat folders")},{menu=false;folder=true})
                    DropdownMenuItem({Text(if(locked) "Remove lock" else "Lock chats")},{
                        menu=false
                        unlock(ctx,if(locked) "Remove chat lock" else "Lock chats") {
                            if(SoulsState.uid==uid) applyToChats(local::isLocked,local::toggleLock)
                        }
                    })
                    if(chats.all {it.isDirect && !it.isSaved} || (one!=null && !one.isSaved))
                        DropdownMenuItem({Text(if(one!=null && !one.isDirect) "Leave" else "Clear and archive")},{menu=false;confirm=true})
                }
            }
        }
    }
    if(folder && one!=null) FolderEditor(local,uid,one.id) {folder=false;done()}
    if(confirm) {
        val leave=one!=null && !one.isDirect
        AlertDialog(onDismissRequest={confirm=false},
            title={Text(if(leave) "Leave this conversation?" else "Clear and archive selected chats?")},
            text={Text(if(leave) "You will stop receiving messages here." else "This hides the history of ${ids.size} selected chat(s) on this device. Other people keep their copies.")},
            dismissButton={TextButton(onClick={confirm=false}) {Text("Cancel")}},
            confirmButton={TextButton(onClick={
                confirm=false
                fun perform() {
                    if(SoulsState.uid!=uid) return
                    if(leave && one!=null) SoulsState.me?.let { me -> vm.launchSafe {SoulsRepo.leave(one,me)} }
                    else ids.forEach {local.clear(it); if(!local.isArchived(it)) local.toggleArchive(it)}
                    done()
                }
                if(ids.any(local::isLocked)) unlock(ctx,"Confirm action") {perform()} else perform()
            }) {Text(if(leave) "Leave" else "Clear and archive")}})
    }
}
