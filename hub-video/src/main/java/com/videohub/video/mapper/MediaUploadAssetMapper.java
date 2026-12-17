package com.videohub.video.mapper;

import com.videohub.video.pojo.VideoContracts.MediaUploadAsset;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface MediaUploadAssetMapper {

    @Insert("""
            INSERT INTO media_upload_asset (
                upload_id, uploader_id, purpose, object_key, content_type, expected_size, status, expires_at
            )
            VALUES (
                #{uploadId}, #{uploaderId}, #{purpose}, #{objectKey}, #{contentType}, #{expectedSize}, 'PENDING', #{expiresAt}
            )
            """)
    int insert(MediaUploadAsset asset);

    @Select("SELECT * FROM media_upload_asset WHERE upload_id = #{uploadId}")
    MediaUploadAsset findByUploadId(@Param("uploadId") String uploadId);

    @Select("SELECT * FROM media_upload_asset WHERE asset_id = #{assetId}")
    MediaUploadAsset findByAssetId(@Param("assetId") String assetId);

    @Update("""
            UPDATE media_upload_asset
            SET asset_id = #{assetId},
                actual_size = #{actualSize},
                checksum = #{checksum},
                status = 'COMPLETED',
                completed_at = CURRENT_TIMESTAMP
            WHERE upload_id = #{uploadId}
              AND status = 'PENDING'
            """)
    int markCompleted(
            @Param("uploadId") String uploadId,
            @Param("assetId") String assetId,
            @Param("actualSize") Long actualSize,
            @Param("checksum") String checksum);
}
