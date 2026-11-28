package com.teleppapp.teleprompter.data.db

import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "scripts", indices = [Index("updatedAt")])
data class ScriptEntity(
    @PrimaryKey val id: String,
    val title: String,
    val body: String,
    /** TEXT hoặc CARDS: dạng dùng khi chạy overlay. */
    val mode: String,
    /** AI, MANUAL, CLIPBOARD, FILE, WEB. */
    val source: String,
    /** Số từ của dạng đang chọn, tính lại mỗi lần lưu. */
    val wordCount: Int,
    val cardCount: Int,
    /** Thời lượng ước tính ở tốc độ mặc định, tính lại mỗi lần lưu. */
    val estimatedSeconds: Int,
    /** Vị trí ký tự (văn bản) hoặc chỉ số thẻ khi dừng, để chạy tiếp. */
    val lastPosition: Int,
    val overlayConfigJson: String?,
    val pinned: Boolean,
    /** Tiêu đề + nội dung đã bỏ dấu, để tìm "kem danh rang" ra "kem đánh răng". */
    val searchKey: String,
    val createdAt: Long,
    val updatedAt: Long,
    /**
     * Khóa link riêng để chỉnh trên trình duyệt: "v2|<linkId>|<hostKey>|<khóa nội dung>" (xem LinkKeys);
     * null = chưa có link. Giá trị cũ dạng phiên Firestore được coi như chưa có link.
     */
    @ColumnInfo(defaultValue = "NULL") val webSessionId: String? = null,
    /** Không còn dùng (bản Firestore cũ lưu mốc đồng bộ ở đây); giữ cột để không phải đổi schema. */
    @ColumnInfo(defaultValue = "0") val webSyncedAt: Long = 0,
)

@Entity(
    tableName = "cards",
    foreignKeys = [ForeignKey(
        entity = ScriptEntity::class,
        parentColumns = ["id"],
        childColumns = ["scriptId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("scriptId")],
)
data class CardEntity(
    @PrimaryKey val id: String,
    val scriptId: String,
    val position: Int,
    val text: String,
)

@Dao
interface ScriptDao {
    @Query("SELECT * FROM scripts ORDER BY pinned DESC, updatedAt DESC")
    fun observeAll(): Flow<List<ScriptEntity>>

    @Query("SELECT * FROM scripts WHERE id = :id")
    suspend fun get(id: String): ScriptEntity?

    @Query("SELECT * FROM scripts WHERE id = :id")
    fun observe(id: String): Flow<ScriptEntity?>

    @Query("SELECT * FROM cards WHERE scriptId = :scriptId ORDER BY position")
    suspend fun cards(scriptId: String): List<CardEntity>

    @Query("SELECT * FROM cards WHERE scriptId = :scriptId ORDER BY position")
    fun observeCards(scriptId: String): Flow<List<CardEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScript(script: ScriptEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCards(cards: List<CardEntity>)

    @Query("DELETE FROM cards WHERE scriptId = :scriptId")
    suspend fun deleteCards(scriptId: String)

    @Transaction
    suspend fun save(script: ScriptEntity, cards: List<CardEntity>) {
        upsertScript(script)
        deleteCards(script.id)
        if (cards.isNotEmpty()) insertCards(cards)
    }

    @Query("DELETE FROM scripts WHERE id = :id")
    suspend fun delete(id: String)

    @Query("UPDATE scripts SET lastPosition = :position WHERE id = :id")
    suspend fun updatePosition(id: String, position: Int)

    @Query("UPDATE scripts SET pinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean)

    @Query("UPDATE scripts SET overlayConfigJson = :json WHERE id = :id")
    suspend fun setOverlayConfig(id: String, json: String?)

    /** Tìm theo tiền tố "v2|<linkId>|" của giá trị lưu (không dùng LIKE vì linkId có dấu _). */
    @Query("SELECT * FROM scripts WHERE substr(webSessionId, 1, length(:prefix)) = :prefix LIMIT 1")
    suspend fun getByWebLinkPrefix(prefix: String): ScriptEntity?

    @Query("SELECT * FROM scripts WHERE webSessionId IS NOT NULL")
    suspend fun webLinked(): List<ScriptEntity>

    @Query("UPDATE scripts SET webSessionId = :sessionId, webSyncedAt = :syncedAt WHERE id = :id")
    suspend fun setWebLink(id: String, sessionId: String?, syncedAt: Long)

    @Query("UPDATE scripts SET webSyncedAt = :syncedAt WHERE id = :id")
    suspend fun setWebSyncedAt(id: String, syncedAt: Long)

    @Query("SELECT COUNT(*) FROM scripts")
    suspend fun count(): Int
}

@Database(
    entities = [ScriptEntity::class, CardEntity::class],
    version = 2,
    exportSchema = true,
    // 1 → 2: thêm webSessionId, webSyncedAt (chỉnh kịch bản trên trình duyệt lâu dài).
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class TeleDatabase : RoomDatabase() {
    abstract fun scriptDao(): ScriptDao
}
