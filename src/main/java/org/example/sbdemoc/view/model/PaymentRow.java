package org.example.sbdemoc.view.model;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 支付记录行（视图层只读模型）。
 *
 * <p>联查 booking 带出订单号，避免页面再去查一次；
 * paidTime 由 SQL 格式化成 yyyy-MM-dd HH:mm，直接展示。</p>
 */
@Data
public class PaymentRow implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long bookingId;
    private String bookingNo;
    private String payMethod;
    private BigDecimal amount;
    private String status;
    private String tradeNo;
    private String paidTime;
}