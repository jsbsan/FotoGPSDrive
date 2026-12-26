package es.jsbsan.fotogpsdrive.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PhotoDao {
    @Query("SELECT * FROM fotos ORDER BY creadaEnMillis DESC")
    fun observeAll(): Flow<List<PhotoEntity>>

    @Query("SELECT * FROM fotos WHERE id = :id")
    fun observeById(id: String): Flow<PhotoEntity?>

    @Query("SELECT * FROM fotos WHERE id = :id")
    suspend fun getById(id: String): PhotoEntity?

    @Insert
    suspend fun insert(photo: PhotoEntity)

    @Query("UPDATE fotos SET nota = :nota WHERE id = :id")
    suspend fun updateNota(id: String, nota: String)

    @Query("DELETE FROM fotos WHERE id = :id")
    suspend fun delete(id: String)
}
