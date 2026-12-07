package org.example.sbdemoc.view;

import org.springframework.util.StringUtils;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.UUID;

/**
 * 页面访问拦截器（分工三 · M7 配套）。
 *
 * <p>项目接口层是 JWT 无状态认证，浏览器地址栏不会带 Authorization 头，
 * 所以页面路由另走一层服务端 Session 判断：员工页面看 session.loginName / session.role，
 * 用户端页面看 session.guestId。接口层（/api/**）完全不受影响，仍然是 JWT + RBAC。</p>
 *
 * <p>同时给所有页面表单下发 CSRF Token：GET 时生成并放进 session 与 request 域，
 * POST 时比对表单里的 _csrf 隐藏域，不一致直接打回登录页。这样任务书 M7
 * “登录页与 CSRF 隐藏域”就有可演示的载体。</p>
 */
public class ViewInterceptor implements org.springframework.web.servlet.HandlerInterceptor {

    /**
     * 表单令牌字段名。
     * <p>刻意不用 Spring Security 默认的 {@code _csrf}：项目接口层是 JWT 且 CSRF 已关闭，
     * 默认名会被 Spring 的请求数据处理链当作“未启用的 CSRF 参数”过滤掉，隐藏域渲染不出来。
     * 页面层使用独立的 {@code _token} 字段自己做校验。</p>
     */
    private static final String CSRF_KEY = "_token";
    /** 放进 request 域的属性名，模板用 ${csrfToken} 取值 */
    private static final String CSRF_ATTR = "csrfToken";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {

        HttpSession session = request.getSession();
        String token = (String) session.getAttribute(CSRF_KEY);
        if (!StringUtils.hasText(token)) {
            token = UUID.randomUUID().toString().replace("-", "");
            session.setAttribute(CSRF_KEY, token);
        }
        request.setAttribute(CSRF_ATTR, token);

        String uri = request.getRequestURI();
        String context = request.getContextPath();
        if (context != null && !context.isEmpty() && uri.startsWith(context)) {
            uri = uri.substring(context.length());
        }

        // 1) 写操作先校验 CSRF Token，失败一律回到登录页，不执行业务
        if ("POST".equalsIgnoreCase(request.getMethod())) {
            String formToken = request.getParameter(CSRF_KEY);
            if (formToken == null || !formToken.equals(token)) {
                response.sendRedirect(context + "/login?tab=user&err=" + enc("页面已过期，请重新提交"));
                return false;
            }
        }

        // 2) 登录页与注册页只需要 Token，不做登录校验
        if ("/login".equals(uri) || "/portal/register".equals(uri)) {
            return true;
        }

        // 3) 用户端页面：只认 session.guestId
        if (uri.startsWith("/portal/")) {
            if (session.getAttribute("guestId") == null) {
                response.sendRedirect(context + "/login?tab=user&err=" + enc("请先登录后再操作"));
                return false;
            }
            return true;
        }

        // 4) 后台页面：必须已登录，且角色要匹配
        String role = (String) session.getAttribute("role");
        if (session.getAttribute("loginName") == null) {
            response.sendRedirect(context + "/login?tab=staff&err=" + enc("请先登录后台账号"));
            return false;
        }
        if (requiresAdmin(uri) && !"ADMIN".equals(role)) {
            response.sendRedirect(context + "/frontdesk?err=" + enc("该页面仅管理员可访问"));
            return false;
        }
        return true;
    }

    /** 经理专属页面：收益面板、房间管理、会员管理、报表、支付记录 */
    private boolean requiresAdmin(String uri) {
        return uri.startsWith("/index")
                || uri.startsWith("/room/")
                || uri.startsWith("/member/")
                || uri.startsWith("/reports/")
                || uri.startsWith("/payment/");
    }

    private String enc(String text) {
        try {
            return URLEncoder.encode(text, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return text;
        }
    }
}