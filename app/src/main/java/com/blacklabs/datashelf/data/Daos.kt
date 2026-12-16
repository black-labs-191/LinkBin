package com.blacklabs.datashelf.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LinkDao {
    @Query("SELECT * FROM links ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<LinkEntity>>

    @Query("SELECT * FROM links WHERE id = :id")
    fun observe(id: Long): Flow<LinkEntity?>

    @Query("SELECT * FROM links")
    suspend fun getAll(): List<LinkEntity>

    @Query("SELECT * FROM links WHERE id = :id")
    suspend fun get(id: Long): LinkEntity?

    @Query("SELECT * FROM links WHERE id IN (:ids)")
    suspend fun getMany(ids: List<Long>): List<LinkEntity>

    @Query("SELECT * FROM links WHERE normalizedUrl = :normalized LIMIT 1")
    suspend fun findByUrl(normalized: String): LinkEntity?

    @Query("SELECT * FROM links WHERE metaStatus = 0 LIMIT :limit")
    suspend fun pending(limit: Int): List<LinkEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(link: LinkEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(link: LinkEntity): Long

    @Update
    suspend fun update(link: LinkEntity)

    @Update
    suspend fun updateAll(links: List<LinkEntity>)

    @Query("DELETE FROM links WHERE id IN (:ids)")
    suspend fun delete(ids: List<Long>)
}

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders")
    suspend fun getAll(): List<FolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(folder: FolderEntity): Long

    @Update
    suspend fun update(folder: FolderEntity)

    @Delete
    suspend fun delete(folder: FolderEntity)

    @Query("UPDATE links SET folderId = :to WHERE folderId = :from")
    suspend fun moveLinks(from: Long, to: Long?)

    @Query("UPDATE folders SET parentId = :to WHERE parentId = :from")
    suspend fun reparent(from: Long, to: Long?)
}

@Dao
interface RuleDao {
    @Query("SELECT * FROM rules ORDER BY domain COLLATE NOCASE")
    fun observeAll(): Flow<List<RuleEntity>>

    @Query("SELECT * FROM rules")
    suspend fun getAll(): List<RuleEntity>

    @Insert
    suspend fun insert(rule: RuleEntity): Long

    @Update
    suspend fun update(rule: RuleEntity)

    @Delete
    suspend fun delete(rule: RuleEntity)
}

@Dao
interface SnapshotDao {
    @Query("SELECT * FROM snapshots WHERE linkId = :linkId")
    suspend fun get(linkId: Long): SnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(snapshot: SnapshotEntity)

    @Query("DELETE FROM snapshots WHERE linkId IN (:ids)")
    suspend fun delete(ids: List<Long>)
}

@Dao
interface FileDao {
    @Query("SELECT * FROM files ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<FileEntity>>

    @Query("SELECT * FROM files")
    suspend fun getAll(): List<FileEntity>

    @Query("SELECT * FROM files WHERE id = :id")
    suspend fun get(id: Long): FileEntity?

    @Insert
    suspend fun insert(file: FileEntity): Long

    @Update
    suspend fun update(file: FileEntity)

    @Delete
    suspend fun delete(file: FileEntity)

    @Query("UPDATE files SET folderId = :to WHERE folderId = :from")
    suspend fun moveAll(from: Long, to: Long?)
}

@Database(
    entities = [LinkEntity::class, FolderEntity::class, RuleEntity::class, SnapshotEntity::class, FileEntity::class],
    version = 3,
    exportSchema = false
)
abstract class AppDb : RoomDatabase() {
    abstract fun files(): FileDao
    abstract fun links(): LinkDao
    abstract fun folders(): FolderDao
    abstract fun rules(): RuleDao
    abstract fun snapshots(): SnapshotDao
}
