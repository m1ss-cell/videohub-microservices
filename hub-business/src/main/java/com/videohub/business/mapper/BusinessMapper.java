package com.videohub.business.mapper;

import com.videohub.business.pojo.BusinessModels.AdDailyStat;
import com.videohub.business.pojo.BusinessModels.AdSlot;
import com.videohub.business.pojo.BusinessModels.AdSlotOrder;
import com.videohub.business.pojo.BusinessModels.Advertisement;
import com.videohub.business.pojo.BusinessModels.CooperationRequest;
import com.videohub.business.pojo.BusinessModels.CreatorPartnerDto;
import com.videohub.business.pojo.BusinessModels.OutboxEvent;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface BusinessMapper {

    // --- AdSlot (legacy) ---
    @Insert("INSERT INTO ad_slot (monthly_price, status, usable) VALUES (#{price}, 0, 0)")
    int addAdSlot(@Param("price") BigDecimal price);

    @Update("UPDATE ad_slot SET status = CASE WHEN status = 0 THEN 1 ELSE 0 END WHERE ad_slot_id = #{adSlotId}")
    int toggleAdSlotStatus(@Param("adSlotId") Integer adSlotId);

    @Select("SELECT * FROM ad_slot WHERE status = 0 AND usable = 0 ORDER BY ad_slot_id ASC")
    List<AdSlot> getUsableAdSlots();

    @Update("UPDATE ad_slot SET usable = 1 WHERE ad_slot_id = #{adSlotId} AND usable = 0")
    int useLegacyAdSlot(@Param("adSlotId") Integer adSlotId);

    // --- AdSlotOrder ---
    @Insert("""
            INSERT INTO ad_slot_order (master_id, lease_term, create_time, total, status, payment_status)
            VALUES (#{masterId}, #{leaseTerm}, #{createTime}, #{total}, 0, 'UNPAID')
            """)
    @Options(useGeneratedKeys = true, keyProperty = "adSlotOrderId", keyColumn = "ad_slot_order_id")
    int createOrder(AdSlotOrder order);

    @Select("SELECT * FROM ad_slot_order WHERE ad_slot_order_id = #{orderId}")
    AdSlotOrder findOrderById(@Param("orderId") Integer orderId);

    @Update("""
            UPDATE ad_slot_order
            SET payment_status = 'PAID',
                paid_time = #{paidTime}
            WHERE ad_slot_order_id = #{orderId}
              AND master_id = #{masterId}
              AND payment_status = 'UNPAID'
            """)
    int confirmOrderPayment(
            @Param("orderId") Integer orderId,
            @Param("masterId") Integer masterId,
            @Param("paidTime") LocalDateTime paidTime);

    @Select("""
            SELECT * FROM ad_slot_order
            WHERE master_id = #{userId}
              AND payment_status = 'PAID'
              AND status = 0
            ORDER BY create_time ASC, ad_slot_order_id ASC
            """)
    List<AdSlotOrder> getUsableOrdersByUserId(@Param("userId") Integer userId);

    @Select("SELECT * FROM ad_slot_order WHERE master_id = #{userId} ORDER BY create_time DESC, ad_slot_order_id DESC")
    List<AdSlotOrder> getAllOrdersByUserId(@Param("userId") Integer userId);

    @Update("""
            UPDATE ad_slot_order
            SET status = 1
            WHERE ad_slot_order_id = #{orderId}
              AND master_id = #{masterId}
              AND payment_status = 'PAID'
              AND status = 0
            """)
    int consumePaidOrder(@Param("orderId") Integer orderId, @Param("masterId") Integer masterId);

    @Update("UPDATE ad_slot_order SET status = 0 WHERE ad_slot_order_id = #{orderId} AND status = 1")
    int refundOrderQuota(@Param("orderId") Integer orderId);

    @Update("UPDATE ad_slot_order SET status = 1 WHERE ad_slot_order_id = #{orderId} AND payment_status = 'PAID' AND status = 0")
    int legacyUseOrder(@Param("orderId") Integer orderId);

    // --- Advertisement ---
    @Insert("""
            INSERT INTO advertisement (
                title, file_path, uploader_id, cover_img, view_count, click_count, impression_count,
                unique_visitors, completion_count, status, ad_slot_order_id, start_time, end_time
            )
            VALUES (
                #{title}, #{filePath}, #{uploaderId}, #{coverImg}, 0, 0, 0,
                0, 0, 'PENDING', #{adSlotOrderId}, #{startTime}, #{endTime}
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "advertisementId", keyColumn = "advertisement_id")
    int insertAdvertisement(Advertisement ad);

    @Select("SELECT * FROM advertisement WHERE advertisement_id = #{adId}")
    Advertisement findAdById(@Param("adId") Integer adId);

    @Update("UPDATE advertisement SET status = 'EXPIRED' WHERE status = 'ACTIVE' AND end_time IS NOT NULL AND end_time < CURRENT_TIMESTAMP")
    int expireOutdatedAds();

    @Select("SELECT * FROM advertisement WHERE status = 'PENDING' ORDER BY create_time ASC, advertisement_id ASC")
    List<Advertisement> getPendingAds();

    @Update("""
            UPDATE advertisement
            SET status = #{nextStatus}
            WHERE advertisement_id = #{adId}
              AND status = 'PENDING'
            """)
    int reviewAdIfPending(@Param("adId") Integer adId, @Param("nextStatus") String nextStatus);

    @Update("UPDATE advertisement SET status = #{nextStatus} WHERE advertisement_id = #{adId}")
    int updateAdStatus(@Param("adId") Integer adId, @Param("nextStatus") String nextStatus);

    @Select("SELECT * FROM advertisement WHERE uploader_id = #{userId} ORDER BY create_time DESC, advertisement_id DESC")
    List<Advertisement> getAdsByUserId(@Param("userId") Integer userId);

    @Select("""
            SELECT * FROM advertisement
            WHERE status = 'ACTIVE'
              AND (end_time IS NULL OR end_time >= CURRENT_TIMESTAMP)
            ORDER BY random()
            LIMIT #{limit}
            """)
    List<Advertisement> getRandomActiveAds(@Param("limit") int limit);

    @Insert("""
            INSERT INTO ad_visitor_daily (advertisement_id, stat_date, visitor_key)
            VALUES (#{adId}, #{statDate}, #{visitorKey})
            ON CONFLICT (advertisement_id, stat_date, visitor_key) DO NOTHING
            """)
    int insertAdDailyVisitor(
            @Param("adId") Integer adId,
            @Param("statDate") LocalDate statDate,
            @Param("visitorKey") String visitorKey);

    @Update("""
            UPDATE advertisement
            SET impression_count = impression_count + 1,
                unique_visitors = unique_visitors + #{uniqueInc}
            WHERE advertisement_id = #{adId}
            """)
    int incrementAdImpression(@Param("adId") Integer adId, @Param("uniqueInc") int uniqueInc);

    @Insert("""
            INSERT INTO ad_daily_stats (advertisement_id, stat_date, impressions, unique_visitors)
            VALUES (#{adId}, #{statDate}, 1, #{uniqueInc})
            ON CONFLICT (advertisement_id, stat_date) DO UPDATE SET
                impressions = ad_daily_stats.impressions + 1,
                unique_visitors = ad_daily_stats.unique_visitors + #{uniqueInc}
            """)
    int incrementAdDailyImpression(
            @Param("adId") Integer adId,
            @Param("statDate") LocalDate statDate,
            @Param("uniqueInc") int uniqueInc);

    @Update("UPDATE advertisement SET click_count = click_count + 1, view_count = view_count + 1 WHERE advertisement_id = #{adId}")
    int incrementAdClick(@Param("adId") Integer adId);

    @Insert("""
            INSERT INTO ad_daily_stats (advertisement_id, stat_date, clicks)
            VALUES (#{adId}, #{statDate}, 1)
            ON CONFLICT (advertisement_id, stat_date) DO UPDATE SET clicks = ad_daily_stats.clicks + 1
            """)
    int incrementAdDailyClick(@Param("adId") Integer adId, @Param("statDate") LocalDate statDate);

    @Update("UPDATE advertisement SET completion_count = completion_count + 1 WHERE advertisement_id = #{adId}")
    int incrementAdCompletion(@Param("adId") Integer adId);

    @Insert("""
            INSERT INTO ad_daily_stats (advertisement_id, stat_date, completions)
            VALUES (#{adId}, #{statDate}, 1)
            ON CONFLICT (advertisement_id, stat_date) DO UPDATE SET completions = ad_daily_stats.completions + 1
            """)
    int incrementAdDailyCompletion(@Param("adId") Integer adId, @Param("statDate") LocalDate statDate);

    @Select("""
            SELECT stat_date,
                   COALESCE(SUM(impressions), 0) AS impressions,
                   COALESCE(SUM(unique_visitors), 0) AS unique_visitors,
                   COALESCE(SUM(clicks), 0) AS clicks,
                   COALESCE(SUM(completions), 0) AS completions
            FROM ad_daily_stats
            WHERE advertisement_id = #{adId}
              AND stat_date BETWEEN #{startDate} AND #{endDate}
            GROUP BY stat_date
            ORDER BY stat_date ASC
            """)
    List<AdDailyStat> getAdDailyStats(
            @Param("adId") Integer adId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Select("""
            SELECT s.stat_date,
                   COALESCE(SUM(s.impressions), 0) AS impressions,
                   COALESCE(SUM(s.unique_visitors), 0) AS unique_visitors,
                   COALESCE(SUM(s.clicks), 0) AS clicks,
                   COALESCE(SUM(s.completions), 0) AS completions
            FROM ad_daily_stats s
            INNER JOIN advertisement a ON a.advertisement_id = s.advertisement_id
            WHERE a.uploader_id = #{uploaderId}
              AND s.stat_date BETWEEN #{startDate} AND #{endDate}
            GROUP BY s.stat_date
            ORDER BY s.stat_date ASC
            """)
    List<AdDailyStat> getAdvertiserDailyStats(
            @Param("uploaderId") Integer uploaderId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    // --- Cooperation ---
    @Select("SELECT user_id, username, nickname, avatar, video_count FROM creator_directory_cache WHERE user_id != #{excludeUserId} ORDER BY video_count DESC, user_id ASC")
    List<CreatorPartnerDto> listCreators(@Param("excludeUserId") Integer excludeUserId);

    @Insert("""
            INSERT INTO cooperation_request (
                initiator_id, target_user_id, cooperation_type, contact_method, contact_info,
                budget, subject, detail, status, version
            )
            VALUES (
                #{initiatorId}, #{targetUserId}, #{cooperationType}, #{contactMethod}, #{contactInfo},
                #{budget}, #{subject}, #{detail}, 'PENDING', 1
            )
            """)
    @Options(useGeneratedKeys = true, keyProperty = "requestId", keyColumn = "request_id")
    int insertCooperation(CooperationRequest req);

    @Select("SELECT * FROM cooperation_request WHERE request_id = #{requestId}")
    CooperationRequest findCooperationById(@Param("requestId") Integer requestId);

    @Select("SELECT * FROM cooperation_request WHERE initiator_id = #{userId} ORDER BY create_time DESC, request_id DESC")
    List<CooperationRequest> findSentCooperations(@Param("userId") Integer userId);

    @Select("SELECT * FROM cooperation_request WHERE target_user_id = #{userId} ORDER BY create_time DESC, request_id DESC")
    List<CooperationRequest> findReceivedCooperations(@Param("userId") Integer userId);

    @Update("""
            UPDATE cooperation_request
            SET status = #{nextStatus},
                reply_note = #{replyNote},
                version = version + 1,
                update_time = CURRENT_TIMESTAMP
            WHERE request_id = #{requestId}
              AND status = #{expectedStatus}
            """)
    int updateCooperationStatusIfCurrent(
            @Param("requestId") Integer requestId,
            @Param("expectedStatus") String expectedStatus,
            @Param("nextStatus") String nextStatus,
            @Param("replyNote") String replyNote);

    // --- Outbox ---
    @Insert("""
            INSERT INTO business_outbox_event (event_id, topic, event_type, aggregate_id, dedup_key, payload, status)
            VALUES (#{eventId}, #{topic}, #{eventType}, #{aggregateId}, #{dedupKey}, #{payload}, 'PENDING')
            """)
    int insertOutbox(OutboxEvent event);

    @Select("SELECT * FROM business_outbox_event WHERE status = 'PENDING' ORDER BY created_at ASC LIMIT #{limit}")
    List<OutboxEvent> findPendingOutbox(@Param("limit") int limit);

    @Update("UPDATE business_outbox_event SET status = 'SENT', sent_at = CURRENT_TIMESTAMP, last_error = NULL WHERE event_id = #{eventId} AND status = 'PENDING'")
    int markOutboxSent(@Param("eventId") String eventId);

    @Update("UPDATE business_outbox_event SET retry_count = retry_count + 1, last_error = #{error}, status = CASE WHEN retry_count + 1 >= 10 THEN 'FAILED' ELSE 'PENDING' END WHERE event_id = #{eventId}")
    int recordOutboxFailure(@Param("eventId") String eventId, @Param("error") String error);
}
