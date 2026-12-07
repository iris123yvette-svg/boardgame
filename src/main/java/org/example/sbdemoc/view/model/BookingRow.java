package org.example.sbdemoc.view.model;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 订单列表行（视图层只读模型）。
 *
 * <p>②号的 BookingVO 只按契约返回 id / bookingNo / roomNo / startDate / endDate / totalPrice / status，
 * 但后台订单列表需要展示下单人、房型、晚数、下单时间，并且要判断“能否支付 / 能否取消”。
 * 这里用视图层自己的模型承接联查结果，不改动②号 VO 的既有字段，避免和接口契约冲突。</p>
 */
@Data
public class BookingRow implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String bookingNo;
    private Long userId;
    /** 下单人姓名，联查 sys_user.real_name */
    private String userRealName;
    private Long roomId;
    private String roomNo;
    /** 房型名称，联查 room_type.name */
    private String typeName;
    private String startDate;
    private String endDate;
    /** 入住晚数，SQL 用 DATEDIFF 算好 */
    private Integer nights;
    private BigDecimal totalPrice;
    private String status;
    /** 下单时间，SQL 已格式化为 yyyy-MM-dd HH:mm */
    private String createTime;

    /** 待支付订单可发起支付 */
    public boolean isPayable() {
        return "PENDING".equals(status);
    }

    /** 待支付与已支付订单可取消，与 BookingServiceImpl.cancel() 的校验口径一致 */
    public boolean isCancelable() {
        return "PENDING".equals(status) || "PAID".equals(status);
    }
}