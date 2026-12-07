package org.example.sbdemoc.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Param;
import org.example.sbdemoc.view.model.BookingRow;
import org.example.sbdemoc.view.model.PaymentRow;
import org.example.sbdemoc.view.model.RoomRow;
import org.example.sbdemoc.view.model.UserRow;

import java.math.BigDecimal;
import java.util.List;

/**
 * 视图层专用只读查询 Mapper（分工三）。
 *
 * <p>为什么单独放一个 Mapper：②号的 BookingMapper / RoomMapper 按接口契约只返回固定字段，
 * 而页面要展示下单人、房型、晚数、房型图片、床型等联查字段，还要支持房号/订单号关键字。
 * 为了<b>不改动②号的 Mapper 接口与 XML、也不改动④号的 Service 方法签名</b>，
 * 页面查询单独形成这一个只读 Mapper，写操作仍然走④号已有的 Service。</p>
 *
 * <p>放在 org.example.sbdemoc.mapper 包下是为了复用启动类上的 {@code @MapperScan}，
 * 不需要再改 SbdemoApplication。</p>
 */
public interface ViewQueryMapper {

    /* ---------------------------- 订单 ---------------------------- */

    /**
     * 订单分页（后台列表 / 我的订单共用）。
     *
     * @param userId   非空时只看该用户，会员页传，后台传 null
     * @param status   单个状态精确过滤
     * @param statusIn 状态集合过滤（我的订单按“进行中 / 历史”分组）
     * @param keyword  订单号 / 房号 / 住客姓名模糊查询
     */
    IPage<BookingRow> selectBookingPage(Page<BookingRow> page,
                                        @Param("userId") Long userId,
                                        @Param("status") String status,
                                        @Param("statusIn") List<String> statusIn,
                                        @Param("keyword") String keyword);

    /** 某状态的全部订单，前台看板“待入住 / 待退房”用 */
    List<BookingRow> selectBookingRowsByStatus(@Param("status") String status);

    /** 最近订单，首页用 */
    List<BookingRow> selectRecentBookings(@Param("limit") int limit);

    /** 全部订单，用于首页/报表的服务端聚合 */
    List<BookingRow> selectAllBookingRows();

    /* ---------------------------- 房间 ---------------------------- */

    /** 房间分页：房型 / 价格区间 / 房态 / 房号关键字任意组合 */
    IPage<RoomRow> selectRoomPage(Page<RoomRow> page,
                                  @Param("roomType") Long roomType,
                                  @Param("minPrice") BigDecimal minPrice,
                                  @Param("maxPrice") BigDecimal maxPrice,
                                  @Param("status") String status,
                                  @Param("keyword") String keyword);

    /** 房间详情 */
    RoomRow selectRoomRow(@Param("id") Long id);

    /** 同房型的其他房间 */
    List<RoomRow> selectRoomsByType(@Param("typeId") Long typeId, @Param("excludeId") Long excludeId);

    /** 按楼层分组用的全量房间 */
    List<RoomRow> selectAllRoomRows();

    /* ---------------------------- 支付 ---------------------------- */

    /** 支付记录分页：状态 / 支付方式 */
    IPage<PaymentRow> selectPaymentPage(Page<PaymentRow> page,
                                        @Param("status") String status,
                                        @Param("method") String method);

    /** 全部支付记录，用于收入与支付方式聚合 */
    List<PaymentRow> selectAllPaymentRows();

    /* ---------------------------- 账号 ---------------------------- */

    /** 账号分页：账号/姓名/手机号关键字、角色、状态 */
    IPage<UserRow> selectUserPage(Page<UserRow> page,
                                  @Param("keyword") String keyword,
                                  @Param("role") String role,
                                  @Param("status") Integer status);
}