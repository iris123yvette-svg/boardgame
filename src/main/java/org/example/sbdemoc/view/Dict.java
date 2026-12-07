package org.example.sbdemoc.view;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;

/**
 * 视图层字典工具 Bean（分工三 · M3）。
 * <p>模板中通过 ${@dict.xxx(...)} 调用，把数据库里的英文枚举转成界面文案与 CSS 类名，
 * 避免页面里写死一长串 th:if 判断。</p>
 *
 * <p>文案统一走 MessageSource（dict.* 键），因此语言切换后状态、支付方式、角色
 * 也会跟着中英切换，而不是只翻译表头。</p>
 *
 * <p>与契约中的取值一一对应：
 * 房间 AVAILABLE / BOOKED / MAINTENANCE，
 * 订单 PENDING / PAID / CHECKED_IN / COMPLETED / CANCELLED / EXPIRED，
 * 支付 PENDING / SUCCESS / REFUNDED，支付方式 ALIPAY / WECHAT / CARD，
 * 角色 GUEST / MEMBER / RECEPTIONIST / ADMIN。</p>
 */
@Component("dict")
public class Dict {

    private final MessageSource messageSource;

    public Dict(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    /** 取国际化文案，缺失时回退到默认中文，保证页面不会出现 key 名。 */
    private String msg(String key, String fallback) {
        return messageSource.getMessage(key, null, fallback, LocaleContextHolder.getLocale());
    }

    private static String name(String prefix, String code) {
        return prefix + "." + code;
    }

    /* ---------------- 房间状态 ---------------- */

    public String room(String status) {
        if (status == null) {
            return "—";
        }
        switch (status) {
            case "AVAILABLE":
            case "BOOKED":
            case "MAINTENANCE":
                return msg(name("dict.room", status), status);
            default:
                return status;
        }
    }

    public String roomPill(String status) {
        if (status == null) {
            return "pill-cancel";
        }
        switch (status) {
            case "AVAILABLE":
                return "pill-free";
            case "BOOKED":
                return "pill-booked";
            case "MAINTENANCE":
                return "pill-repair";
            default:
                return "pill-cancel";
        }
    }

    /* ---------------- 订单状态 ---------------- */

    public String booking(String status) {
        if (status == null) {
            return "—";
        }
        switch (status) {
            case "PENDING":
            case "PAID":
            case "CHECKED_IN":
            case "COMPLETED":
            case "CANCELLED":
            case "EXPIRED":
                return msg(name("dict.booking", status), status);
            default:
                return status;
        }
    }

    public String bookingPill(String status) {
        if (status == null) {
            return "pill-cancel";
        }
        switch (status) {
            case "PENDING":
                return "pill-warn";
            case "PAID":
                return "pill-in";
            case "CHECKED_IN":
                return "pill-in";
            case "COMPLETED":
                return "pill-ok";
            case "CANCELLED":
                return "pill-cancel";
            case "EXPIRED":
                return "pill-cancel";
            default:
                return "pill-cancel";
        }
    }

    /* ---------------- 支付 ---------------- */

    public String method(String payMethod) {
        if (payMethod == null) {
            return "—";
        }
        switch (payMethod) {
            case "ALIPAY":
            case "WECHAT":
            case "CARD":
                return msg(name("dict.method", payMethod), payMethod);
            default:
                return payMethod;
        }
    }

    public String pay(String status) {
        if (status == null) {
            return "—";
        }
        switch (status) {
            case "PENDING":
            case "SUCCESS":
            case "REFUNDED":
                return msg(name("dict.pay", status), status);
            default:
                return status;
        }
    }

    public String payPill(String status) {
        if (status == null) {
            return "pill-cancel";
        }
        switch (status) {
            case "PENDING":
                return "pill-warn";
            case "SUCCESS":
                return "pill-ok";
            case "REFUNDED":
                return "pill-cancel";
            default:
                return "pill-cancel";
        }
    }

    /* ---------------- 角色 ---------------- */

    public String role(String role) {
        if (role == null) {
            return "—";
        }
        switch (role) {
            case "ADMIN":
            case "RECEPTIONIST":
            case "MEMBER":
            case "GUEST":
                return msg(name("dict.role", role), role);
            default:
                return role;
        }
    }

    /** 顶栏身份说明，如“管理员 · 经理工作台”。 */
    public String roleText(String role) {
        if (role == null) {
            return "";
        }
        switch (role) {
            case "ADMIN":
            case "RECEPTIONIST":
            case "MEMBER":
            case "GUEST":
                return msg(name("dict.roleText", role), role);
            default:
                return role;
        }
    }

    public String rolePill(String role) {
        if (role == null) {
            return "pill-cancel";
        }
        switch (role) {
            case "ADMIN":
                return "pill-in";
            case "RECEPTIONIST":
                return "pill-booked";
            case "MEMBER":
                return "pill-ok";
            default:
                return "pill-cancel";
        }
    }

    /* ---------------- 隐私脱敏 ---------------- */

    /**
     * 手机号脱敏：13800000004 → 138****0004。
     * <p>任务书要求页面不出现明文个人信息，列表页统一走这里。</p>
     */
    public String phone(String phone) {
        if (phone == null || phone.trim().isEmpty()) {
            return msg("dict.blank", "未填写");
        }
        String p = phone.trim();
        if (p.length() < 7) {
            return "***";
        }
        return p.substring(0, 3) + "****" + p.substring(p.length() - 4);
    }
}