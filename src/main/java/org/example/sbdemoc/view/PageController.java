package org.example.sbdemoc.view;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.example.sbdemoc.common.BusinessException;
import org.example.sbdemoc.dto.BookingCreateDTO;
import org.example.sbdemoc.dto.LoginDTO;
import org.example.sbdemoc.dto.PaymentCreateDTO;
import org.example.sbdemoc.dto.RegisterDTO;
import org.example.sbdemoc.entity.Room;
import org.example.sbdemoc.entity.RoomType;
import org.example.sbdemoc.entity.SysUser;
import org.example.sbdemoc.mapper.BookingMapper;
import org.example.sbdemoc.mapper.RoomMapper;
import org.example.sbdemoc.mapper.RoomTypeMapper;
import org.example.sbdemoc.mapper.SysUserMapper;
import org.example.sbdemoc.mapper.ViewQueryMapper;
import org.example.sbdemoc.service.AuthService;
import org.example.sbdemoc.service.BookingService;
import org.example.sbdemoc.service.PaymentService;
import org.example.sbdemoc.view.model.BookingRow;
import org.example.sbdemoc.view.model.ChartData;
import org.example.sbdemoc.view.model.PaymentRow;
import org.example.sbdemoc.view.model.RoomRow;
import org.example.sbdemoc.view.model.TypeCard;
import org.example.sbdemoc.view.model.UserRow;
import org.example.sbdemoc.vo.LoginVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.servlet.http.HttpSession;
import java.io.UnsupportedEncodingException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.LongFunction;

/**
 * 页面控制器（分工三 · 视图层入口）。
 *
 * <p>职责边界：只做“取数 → 塞 Model → 返回模板名”，业务规则一律调用④号已有的 Service
 * （AuthService / BookingService / PaymentService / RoomService），不重复实现校验与状态机。
 * 页面上的写操作也复用同一套 Service，所以接口层与页面层的行为保持一致。</p>
 *
 * <p>页面登录态放在 Session（浏览器地址栏无法携带 JWT），接口层仍是 JWT 无状态认证，
 * 两者互不影响。</p>
 */
@Controller
public class PageController {

    private static final Logger log = LoggerFactory.getLogger(PageController.class);

    /** “进行中”的订单状态：我的订单第一个 tab */
    private static final List<String> ACTIVE_STATUS = Arrays.asList("PENDING", "PAID", "CHECKED_IN");
    /** “历史”的订单状态 */
    private static final List<String> HISTORY_STATUS = Arrays.asList("COMPLETED", "CANCELLED", "EXPIRED");
    /** 计入营收与间夜的状态（不含已取消、已过期） */
    private static final List<String> VALID_STATUS = Arrays.asList("PENDING", "PAID", "CHECKED_IN", "COMPLETED");
    /** 订单状态展示顺序与配色，环形图用 */
    private static final List<String> STATUS_ORDER =
            Arrays.asList("PENDING", "PAID", "CHECKED_IN", "COMPLETED", "CANCELLED", "EXPIRED");
    private static final List<String> STATUS_COLORS =
            Arrays.asList("#f59e0b", "#2563eb", "#0ea5e9", "#059669", "#94a3b8", "#ef4444");
    private static final List<String> PAY_METHODS = Arrays.asList("ALIPAY", "WECHAT", "CARD");

    private static final DateTimeFormatter MD = DateTimeFormatter.ofPattern("MM-dd");
    private static final int PAGE_SIZE = 5;

    private final AuthService authService;
    private final BookingService bookingService;
    private final PaymentService paymentService;
    private final RoomTypeMapper roomTypeMapper;
    private final RoomMapper roomMapper;
    private final SysUserMapper sysUserMapper;
    private final BookingMapper bookingMapper;
    private final ViewQueryMapper viewQueryMapper;

    public PageController(AuthService authService, BookingService bookingService,
                          PaymentService paymentService,
                          RoomTypeMapper roomTypeMapper, RoomMapper roomMapper,
                          SysUserMapper sysUserMapper, BookingMapper bookingMapper,
                          ViewQueryMapper viewQueryMapper) {
        this.authService = authService;
        this.bookingService = bookingService;
        this.paymentService = paymentService;
        this.roomTypeMapper = roomTypeMapper;
        this.roomMapper = roomMapper;
        this.sysUserMapper = sysUserMapper;
        this.bookingMapper = bookingMapper;
        this.viewQueryMapper = viewQueryMapper;
    }

    /* ==================================================================
     *  登录 / 注册 / 退出
     * ================================================================== */

    @GetMapping("/")
    public String root() {
        return "redirect:/portal";
    }

    @GetMapping("/login")
    public String loginPage(@RequestParam(defaultValue = "user") String tab,
                            @RequestParam(required = false) String err,
                            Model model) {
        model.addAttribute("tab", tab);
        model.addAttribute("err", err);
        model.addAttribute("statUsers", countUsers(null, null));
        model.addAttribute("statRooms", viewQueryMapper.selectAllRoomRows().size());
        model.addAttribute("statBookings", viewQueryMapper.selectAllBookingRows().size());
        return "login";
    }

    /**
     * 表单登录：走④号的 AuthService（BCrypt 校验），成功后把用户写进 Session。
     * 同时校验“登录入口与账号角色是否匹配”，避免用员工账号从用户入口登录。
     */
    @PostMapping("/login")
    public String doLogin(@RequestParam String username,
                          @RequestParam String password,
                          @RequestParam(defaultValue = "user") String tab,
                          HttpSession session) {
        LoginDTO dto = new LoginDTO();
        dto.setUsername(username);
        dto.setPassword(password);
        try {
            LoginVO vo = authService.login(dto);
            String role = vo.getRole();
            boolean staff = "ADMIN".equals(role) || "RECEPTIONIST".equals(role);

            if ("user".equals(tab) && staff) {
                return "redirect:/login?tab=user&err=" + enc("该账号是员工账号，请从“前台登录”或“经理登录”进入");
            }
            if ("staff".equals(tab) && !staff) {
                return "redirect:/login?tab=staff&err=" + enc("该账号不是员工账号，请从“用户登录”进入");
            }
            if ("manager".equals(tab) && !"ADMIN".equals(role)) {
                return "redirect:/login?tab=manager&err=" + enc("该账号不是管理员账号");
            }

            String realName = vo.getRealName() == null ? vo.getUsername() : vo.getRealName();
            session.setAttribute("role", role);
            session.setAttribute("roleText", roleText(role));
            session.setAttribute("loginName", realName);
            session.setAttribute("loginInitial", initial(realName));
            session.setAttribute("staffId", vo.getUserId());
            session.setAttribute("jwt", vo.getToken());

            if (staff) {
                // 员工同时可以在用户端看页面，但不写入 guestId，避免误判为会员下单
                return "ADMIN".equals(role) ? "redirect:/index" : "redirect:/frontdesk";
            }

            session.setAttribute("guestId", vo.getUserId());
            session.setAttribute("guestName", realName);
            session.setAttribute("guestInitial", initial(realName));
            return "redirect:/portal";
        } catch (BusinessException e) {
            log.warn("页面登录失败：{}，原因：{}", username, e.getMessage());
            return "redirect:/login?tab=" + tab + "&err=" + enc(e.getMessage());
        }
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/login";
    }

    @GetMapping("/portal/register")
    public String registerPage(Model model) {
        return "portal/register";
    }

    @PostMapping("/portal/register")
    public String doRegister(@RequestParam String username,
                             @RequestParam String password,
                             @RequestParam String password2,
                             @RequestParam(required = false) String realName,
                             @RequestParam(required = false) String phone,
                             HttpSession session,
                             Model model) {
        model.addAttribute("regUsername", username);
        model.addAttribute("regRealName", realName);
        model.addAttribute("regPhone", phone);

        if (password2 != null && !password2.equals(password)) {
            model.addAttribute("regErr", "两次输入的密码不一致");
            return "portal/register";
        }
        RegisterDTO dto = new RegisterDTO();
        dto.setUsername(username);
        dto.setPassword(password);
        dto.setRealName(realName);
        dto.setPhone(phone == null || phone.trim().isEmpty() ? null : phone.trim());
        try {
            authService.register(dto);

            // 注册成功后直接登录，省一次输入
            LoginDTO login = new LoginDTO();
            login.setUsername(username);
            login.setPassword(password);
            LoginVO vo = authService.login(login);
            String name = vo.getRealName() == null ? vo.getUsername() : vo.getRealName();
            session.setAttribute("guestId", vo.getUserId());
            session.setAttribute("guestName", name);
            session.setAttribute("guestInitial", initial(name));
            session.setAttribute("role", vo.getRole());
            session.setAttribute("roleText", roleText(vo.getRole()));
            session.setAttribute("loginName", name);
            session.setAttribute("loginInitial", initial(name));
            return "redirect:/portal?msg=" + enc("注册成功，欢迎入住");
        } catch (BusinessException e) {
            model.addAttribute("regErr", e.getMessage());
            return "portal/register";
        }
    }

    /* ==================================================================
     *  经理端：收益面板 / 报表
     * ================================================================== */

    @GetMapping("/index")
    public String index(Model model) {
        List<BookingRow> bookings = viewQueryMapper.selectAllBookingRows();
        List<PaymentRow> payments = viewQueryMapper.selectAllPaymentRows();
        List<RoomRow> rooms = viewQueryMapper.selectAllRoomRows();

        BigDecimal collected = BigDecimal.ZERO;
        BigDecimal refundAmount = BigDecimal.ZERO;
        int refundedCount = 0;
        for (PaymentRow p : payments) {
            if ("SUCCESS".equals(p.getStatus())) {
                collected = collected.add(nz(p.getAmount()));
            } else if ("REFUNDED".equals(p.getStatus())) {
                refundAmount = refundAmount.add(nz(p.getAmount()));
                refundedCount++;
            }
        }

        int bookingCount = 0;
        long nights = 0;
        BigDecimal validAmount = BigDecimal.ZERO;
        for (BookingRow b : bookings) {
            if (VALID_STATUS.contains(b.getStatus())) {
                bookingCount++;
                nights += b.getNights() == null ? 0 : b.getNights();
                validAmount = validAmount.add(nz(b.getTotalPrice()));
            }
        }

        model.addAttribute("revenue", collected.add(refundAmount));
        model.addAttribute("refundAmount", refundAmount);
        model.addAttribute("netRevenue", collected);
        model.addAttribute("refunded", refundedCount);
        model.addAttribute("bookingCount", bookingCount);
        model.addAttribute("nights", nights);
        model.addAttribute("roomCount", rooms.size());
        model.addAttribute("adr", nights == 0 ? BigDecimal.ZERO
                : validAmount.divide(BigDecimal.valueOf(nights), 0, RoundingMode.HALF_UP));
        model.addAttribute("totalUsers", countUsers(null, null));
        model.addAttribute("memberCount", countUsers("MEMBER", null));
        model.addAttribute("staffCount", countUsers("RECEPTIONIST", null) + countUsers("ADMIN", null));

        // 房态
        long available = rooms.stream().filter(r -> "AVAILABLE".equals(r.getStatus())).count();
        long booked = rooms.stream().filter(r -> "BOOKED".equals(r.getStatus())).count();
        long maintenance = rooms.stream().filter(r -> "MAINTENANCE".equals(r.getStatus())).count();
        model.addAttribute("available", available);
        model.addAttribute("booked", booked);
        model.addAttribute("maintenance", maintenance);
        model.addAttribute("pctAvailable", pct(available, rooms.size()));
        model.addAttribute("pctBooked", pct(booked, rooms.size()));
        model.addAttribute("pctMaintenance", pct(maintenance, rooms.size()));

        // 近 7 日收款趋势
        List<String> labels = new ArrayList<>();
        List<BigDecimal> dailyMoney = new ArrayList<>();
        for (LocalDate d : lastDayList(7)) {
            labels.add(d.format(MD));
            dailyMoney.add(sumMoneyOn(payments, d));
        }
        model.addAttribute("dailyLabels", labels);
        model.addAttribute("dailyMoney", dailyMoney);
        model.addAttribute("trend", ChartData.trend(labels, dailyMoney));

        model.addAttribute("methodBars", methodBars(payments));
        model.addAttribute("typeBars", typeBars(bookings));
        model.addAttribute("statusDonut", statusDonut(bookings));
        model.addAttribute("recentList", viewQueryMapper.selectRecentBookings(6));
        return "index";
    }

    @GetMapping("/reports/stats")
    public String reports(Model model) {
        List<BookingRow> bookings = viewQueryMapper.selectAllBookingRows();
        List<PaymentRow> payments = viewQueryMapper.selectAllPaymentRows();
        List<RoomRow> rooms = viewQueryMapper.selectAllRoomRows();
        List<RoomType> types = roomTypeMapper.selectAllOrderByPrice();

        BigDecimal revenue = BigDecimal.ZERO;
        for (PaymentRow p : payments) {
            if ("SUCCESS".equals(p.getStatus())) {
                revenue = revenue.add(nz(p.getAmount()));
            }
        }

        int validCount = 0;
        long nights = 0;
        for (BookingRow b : bookings) {
            if (VALID_STATUS.contains(b.getStatus())) {
                validCount++;
                nights += b.getNights() == null ? 0 : b.getNights();
            }
        }

        List<String> labels = new ArrayList<>();
        List<BigDecimal> dailyCounts = new ArrayList<>();
        long weekNights = 0;
        BigDecimal weekMoney = BigDecimal.ZERO;
        long peak = 0;
        for (LocalDate d : lastDayList(7)) {
            labels.add(d.format(MD));
            long count = 0;
            for (BookingRow b : bookings) {
                if (d.toString().equals(b.getStartDate()) && VALID_STATUS.contains(b.getStatus())) {
                    count++;
                }
            }
            dailyCounts.add(BigDecimal.valueOf(count));
            weekNights += count;
            weekMoney = weekMoney.add(sumMoneyOn(payments, d));
            peak = Math.max(peak, count);
        }

        model.addAttribute("revenue", revenue);
        model.addAttribute("nights", nights);
        model.addAttribute("adr", nights == 0 ? BigDecimal.ZERO
                : revenue.divide(BigDecimal.valueOf(nights), 0, RoundingMode.HALF_UP));
        model.addAttribute("avgNights", validCount == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(nights).divide(BigDecimal.valueOf(validCount), 1, RoundingMode.HALF_UP));
        model.addAttribute("validCount", validCount);
        model.addAttribute("bookingCount", bookings.size());
        model.addAttribute("roomCount", rooms.size());
        model.addAttribute("trend", ChartData.trend(labels, dailyCounts));
        model.addAttribute("dailyCounts", dailyCounts);
        model.addAttribute("weekNights", weekNights);
        model.addAttribute("weekMoney", weekMoney);
        model.addAttribute("peakCount", peak);
        model.addAttribute("statusDonut", statusDonut(bookings));
        model.addAttribute("typeBars", typeBars(bookings));
        model.addAttribute("methodBars", methodBars(payments));

        List<String> typeNames = new ArrayList<>();
        List<BigDecimal> typePrices = new ArrayList<>();
        for (RoomType t : types) {
            typeNames.add(t.getName());
            typePrices.add(nz(t.getPrice()));
        }
        model.addAttribute("priceBars", ChartData.bars(typeNames, typePrices));
        return "reports/stats";
    }

    /* ==================================================================
     *  前台：房态看板
     * ================================================================== */

    @GetMapping("/frontdesk")
    public String frontdesk(@RequestParam(required = false) String err, Model model) {
        List<RoomRow> rooms = viewQueryMapper.selectAllRoomRows();
        Map<Integer, List<RoomRow>> byFloor = new TreeMap<>();
        for (RoomRow r : rooms) {
            byFloor.computeIfAbsent(r.getFloor() == null ? 0 : r.getFloor(), k -> new ArrayList<>()).add(r);
        }
        long available = rooms.stream().filter(r -> "AVAILABLE".equals(r.getStatus())).count();
        long booked = rooms.stream().filter(r -> "BOOKED".equals(r.getStatus())).count();
        long maintenance = rooms.stream().filter(r -> "MAINTENANCE".equals(r.getStatus())).count();

        model.addAttribute("roomsByFloor", byFloor);
        model.addAttribute("arrivals", viewQueryMapper.selectBookingRowsByStatus("PAID"));
        model.addAttribute("departures", viewQueryMapper.selectBookingRowsByStatus("CHECKED_IN"));
        model.addAttribute("roomCount", rooms.size());
        model.addAttribute("available", available);
        model.addAttribute("booked", booked);
        model.addAttribute("maintenance", maintenance);
        model.addAttribute("errMsg", err);
        return "frontdesk/board";
    }

    /* ==================================================================
     *  经理端：房间管理（新增 / 修改 / 删除 + 分页 + 回显）
     * ================================================================== */

    @GetMapping("/room/list")
    public String roomList(@RequestParam(defaultValue = "1") int pageNum,
                           @RequestParam(defaultValue = "5") int pageSize,
                           @RequestParam(required = false) String keyword,
                           @RequestParam(required = false) String status,
                           @RequestParam(required = false) Long typeId,
                           Model model) {
        model.addAttribute("pageData", roomPage(pageNum, pageSize, keyword, status, typeId));
        model.addAttribute("keyword", keyword);
        model.addAttribute("status", status);
        model.addAttribute("typeId", typeId);
        model.addAttribute("types", roomTypeMapper.selectAllOrderByPrice());
        model.addAttribute("query", buildQuery("keyword", keyword, "status", status,
                "typeId", typeId == null ? null : typeId.toString()));
        return "room/list";
    }

    /** 新增与修改共用同一个表单：id 为空是新增，不为空是修改（页面用 data-* 回显） */
    @PostMapping("/room/save")
    public String saveRoom(@RequestParam(required = false) Long id,
                           @RequestParam String roomNo,
                           @RequestParam Integer floor,
                           @RequestParam Long typeId,
                           @RequestParam String status,
                           RedirectAttributes ra) {
        String no = roomNo == null ? "" : roomNo.trim();
        if (!no.matches("\\d{3}")) {
            ra.addFlashAttribute("errMsg", "房间号必须是 3 位数字");
            return "redirect:/room/list";
        }
        if (floor == null || floor < 2 || floor > 5) {
            ra.addFlashAttribute("errMsg", "楼层只能是 2—5");
            return "redirect:/room/list";
        }
        if (!Arrays.asList("AVAILABLE", "BOOKED", "MAINTENANCE").contains(status)) {
            ra.addFlashAttribute("errMsg", "房态取值不合法");
            return "redirect:/room/list";
        }
        Room same = roomMapper.selectByRoomNo(no);
        if (same != null && (id == null || !same.getId().equals(id))) {
            ra.addFlashAttribute("errMsg", "房间号 " + no + " 已存在");
            return "redirect:/room/list";
        }

        Room room = new Room();
        room.setRoomNo(no);
        room.setFloor(floor);
        room.setTypeId(typeId);
        room.setStatus(status);
        if (id == null) {
            roomMapper.insert(room);
            ra.addFlashAttribute("msg", "已新增房间 " + no);
        } else {
            room.setId(id);
            roomMapper.updateById(room);
            ra.addFlashAttribute("msg", "已修改房间 " + no);
        }
        return "redirect:/room/list";
    }

    @PostMapping("/room/delete")
    public String deleteRoom(@RequestParam Long id, RedirectAttributes ra) {
        Room room = roomMapper.selectById(id);
        if (room == null) {
            ra.addFlashAttribute("errMsg", "房间不存在");
            return "redirect:/room/list";
        }
        if (bookingMapper.countValidByRoomId(id) > 0) {
            ra.addFlashAttribute("errMsg", "房间 " + room.getRoomNo() + " 还有有效订单，不能删除");
            return "redirect:/room/list";
        }
        roomMapper.deleteById(id);
        ra.addFlashAttribute("msg", "已删除房间 " + room.getRoomNo());
        return "redirect:/room/list";
    }

    /* ==================================================================
     *  前台：订单 / 支付记录
     * ================================================================== */

    @GetMapping("/booking/list")
    public String bookingList(@RequestParam(defaultValue = "1") int pageNum,
                              @RequestParam(defaultValue = "5") int pageSize,
                              @RequestParam(required = false) String keyword,
                              @RequestParam(required = false) String status,
                              Model model) {
        model.addAttribute("pageData", bookingPage(pageNum, pageSize, null, status, null, keyword));
        model.addAttribute("keyword", keyword);
        model.addAttribute("status", status);
        model.addAttribute("query", buildQuery("keyword", keyword, "status", status));
        return "booking/list";
    }

    @PostMapping("/booking/check-in")
    public String checkIn(@RequestParam Long id, RedirectAttributes ra) {
        return act(ra, () -> bookingService.checkIn(id), "已办理入住", "办理入住失败", "/frontdesk");
    }

    @PostMapping("/booking/check-out")
    public String checkOut(@RequestParam Long id, RedirectAttributes ra) {
        return act(ra, () -> bookingService.checkOut(id), "已办理退房，房间恢复可预订", "办理退房失败", "/frontdesk");
    }

    @PostMapping("/booking/cancel")
    public String cancelBooking(@RequestParam Long id, RedirectAttributes ra) {
        return act(ra, () -> bookingService.cancel(id), "订单已取消", "取消失败", "/frontdesk");
    }

    @GetMapping("/member/list")
    public String memberList(@RequestParam(defaultValue = "1") int pageNum,
                             @RequestParam(defaultValue = "5") int pageSize,
                             @RequestParam(required = false) String keyword,
                             @RequestParam(required = false) String role,
                             @RequestParam(required = false) String status,
                             Model model) {
        Integer st = (status == null || status.isEmpty()) ? null : Integer.valueOf(status);
        model.addAttribute("pageData", userPage(pageNum, pageSize, keyword, role, st));
        model.addAttribute("keyword", keyword);
        model.addAttribute("role", role);
        model.addAttribute("status", status);
        model.addAttribute("totalUsers", countUsers(null, null));
        model.addAttribute("memberCount", countUsers("MEMBER", null));
        model.addAttribute("staffCount", countUsers("RECEPTIONIST", null) + countUsers("ADMIN", null));
        model.addAttribute("query", buildQuery("keyword", keyword, "role", role, "status", status));
        return "member/list";
    }

    @GetMapping("/payment/list")
    public String paymentList(@RequestParam(defaultValue = "1") int pageNum,
                              @RequestParam(defaultValue = "5") int pageSize,
                              @RequestParam(required = false) String status,
                              @RequestParam(required = false) String method,
                              Model model) {
        model.addAttribute("pageData", paymentPage(pageNum, pageSize, status, method));
        model.addAttribute("status", status);
        model.addAttribute("method", method);
        model.addAttribute("query", buildQuery("status", status, "method", method));
        return "payment/list";
    }

    @PostMapping("/payment/refund")
    public String refund(@RequestParam Long id, RedirectAttributes ra) {
        return act(ra, () -> paymentService.refund(id, "管理员在前台页面发起退款"),
                "退款成功，对应订单已取消", "退款失败", "/payment/list");
    }

    /* ==================================================================
     *  用户端：门户 / 房间 / 我的订单
     * ================================================================== */

    @GetMapping("/portal")
    public String portal(@RequestParam(required = false) String msg, Model model) {
        List<RoomRow> rooms = viewQueryMapper.selectAllRoomRows();
        List<TypeCard> types = typeCards(rooms);
        model.addAttribute("types", types);
        model.addAttribute("roomCount", rooms.size());
        model.addAttribute("availableCount",
                rooms.stream().filter(r -> "AVAILABLE".equals(r.getStatus())).count());
        model.addAttribute("typeCount", types.size());
        model.addAttribute("msg", msg);
        return "portal/index";
    }

    @GetMapping("/portal/rooms")
    public String portalRooms(@RequestParam(defaultValue = "1") int pageNum,
                              @RequestParam(defaultValue = "6") int pageSize,
                              @RequestParam(required = false) Long roomType,
                              @RequestParam(required = false) BigDecimal minPrice,
                              @RequestParam(required = false) BigDecimal maxPrice,
                              @RequestParam(required = false) String status,
                              @RequestParam(required = false) String keyword,
                              Model model) {
        model.addAttribute("pageData", roomPage(pageNum, pageSize, keyword, status, roomType, minPrice, maxPrice));
        model.addAttribute("types", typeCards(viewQueryMapper.selectAllRoomRows()));
        model.addAttribute("roomType", roomType);
        model.addAttribute("minPrice", minPrice);
        model.addAttribute("maxPrice", maxPrice);
        model.addAttribute("status", status);
        model.addAttribute("keyword", keyword);
        model.addAttribute("query", buildQuery(
                "roomType", roomType == null ? null : roomType.toString(),
                "minPrice", minPrice == null ? null : minPrice.toPlainString(),
                "maxPrice", maxPrice == null ? null : maxPrice.toPlainString(),
                "status", status,
                "keyword", keyword));
        return "portal/rooms";
    }

    @GetMapping("/portal/rooms/{id}")
    public String roomDetail(@PathVariable Long id,
                             @RequestParam(required = false) String bookStart,
                             @RequestParam(required = false) String bookEnd,
                             Model model) {
        RoomRow room = viewQueryMapper.selectRoomRow(id);
        if (room == null) {
            return "redirect:/portal/rooms";
        }
        List<RoomRow> sameType = viewQueryMapper.selectRoomsByType(room.getTypeId(), id);
        TypeCard type = typeCards(viewQueryMapper.selectAllRoomRows()).stream()
                .filter(t -> t.getId().equals(room.getTypeId()))
                .findFirst().orElse(new TypeCard());

        model.addAttribute("room", room);
        model.addAttribute("type", type);
        model.addAttribute("sameType", sameType);
        model.addAttribute("today", LocalDate.now().toString());
        model.addAttribute("bookStart", bookStart);
        model.addAttribute("bookEnd", bookEnd);
        return "portal/room-detail";
    }

    /** 提交预订：交给④号的 BookingService 做日期校验、冲突判断与价格计算 */
    @PostMapping("/portal/book")
    public String book(@RequestParam Long roomId,
                       @RequestParam String startDate,
                       @RequestParam String endDate,
                       HttpSession session,
                       RedirectAttributes ra) {
        Long userId = (Long) session.getAttribute("guestId");
        if (userId == null) {
            return "redirect:/login?tab=user&err=" + enc("请先登录后再预订");
        }
        BookingCreateDTO dto = new BookingCreateDTO();
        dto.setRoomId(roomId);
        try {
            dto.setStartDate(LocalDate.parse(startDate));
            dto.setEndDate(LocalDate.parse(endDate));
        } catch (Exception e) {
            ra.addFlashAttribute("errMsg", "日期格式不正确，请重新选择");
            return "redirect:/portal/rooms/" + roomId;
        }
        try {
            bookingService.create(userId, dto);
            ra.addFlashAttribute("msg", "预订成功，请在“我的预订”中完成支付");
            return "redirect:/portal/mine";
        } catch (BusinessException e) {
            ra.addFlashAttribute("errMsg", e.getMessage());
            return "redirect:/portal/rooms/" + roomId;
        }
    }

    @PostMapping("/portal/pay")
    public String pay(@RequestParam Long bookingId,
                      @RequestParam String payMethod,
                      RedirectAttributes ra) {
        PaymentCreateDTO dto = new PaymentCreateDTO();
        dto.setBookingId(bookingId);
        dto.setPayMethod(payMethod);
        return act(ra, () -> paymentService.pay(dto), "支付成功，订单状态已更新", "支付失败", "/portal/mine");
    }

    @PostMapping("/portal/cancel")
    public String cancel(@RequestParam Long bookingId, RedirectAttributes ra) {
        return act(ra, () -> bookingService.cancel(bookingId), "订单已取消", "取消失败", "/portal/mine");
    }

    @GetMapping("/portal/mine")
    public String mine(@RequestParam(required = false) String tab,
                       @RequestParam(defaultValue = "1") int pageNum,
                       @RequestParam(defaultValue = "5") int pageSize,
                       HttpSession session,
                       Model model) {
        Long userId = (Long) session.getAttribute("guestId");
        if (userId == null) {
            return "redirect:/login?tab=user&err=" + enc("请先登录");
        }
        String current = "history".equals(tab) ? "history" : "active";

        List<BookingRow> all = viewQueryMapper.selectAllBookingRows();
        BigDecimal paidTotal = BigDecimal.ZERO;
        int activeCount = 0;
        int historyCount = 0;
        for (BookingRow b : all) {
            if (!userId.equals(b.getUserId())) {
                continue;
            }
            if (ACTIVE_STATUS.contains(b.getStatus())) {
                activeCount++;
            } else {
                historyCount++;
            }
            if (Arrays.asList("PAID", "CHECKED_IN", "COMPLETED").contains(b.getStatus())) {
                paidTotal = paidTotal.add(nz(b.getTotalPrice()));
            }
        }

        SysUser user = sysUserMapper.selectById(userId);
        model.addAttribute("pageData", bookingPage(pageNum, pageSize, userId, null,
                "history".equals(current) ? HISTORY_STATUS : ACTIVE_STATUS, null));
        model.addAttribute("query", "tab=" + current);
        model.addAttribute("tab", current);
        model.addAttribute("user", user);
        model.addAttribute("paidTotal", paidTotal);
        model.addAttribute("activeCount", activeCount);
        model.addAttribute("historyCount", historyCount);
        return "portal/mine";
    }

    @GetMapping("/portal/logout")
    public String portalLogout(HttpSession session) {
        session.invalidate();
        return "redirect:/portal";
    }

    /* ==================================================================
     *  分页与查询辅助（含越界页码处理）
     * ================================================================== */

    private PageView<BookingRow> bookingPage(int pageNum, int pageSize, Long userId,
                                             String status, List<String> statusIn, String keyword) {
        int requested = Math.max(1, pageNum);
        int size = pageSize < 1 ? PAGE_SIZE : Math.min(pageSize, 100);
        IPage<BookingRow> raw = viewQueryMapper.selectBookingPage(
                new Page<>(requested, size), userId, status, statusIn, keyword);
        return clamp(raw, requested, p -> viewQueryMapper.selectBookingPage(
                new Page<>(p, size), userId, status, statusIn, keyword));
    }

    private PageView<RoomRow> roomPage(int pageNum, int pageSize, String keyword,
                                       String status, Long roomType) {
        return roomPage(pageNum, pageSize, keyword, status, roomType, null, null);
    }

    private PageView<RoomRow> roomPage(int pageNum, int pageSize, String keyword, String status,
                                       Long roomType, BigDecimal minPrice, BigDecimal maxPrice) {
        int requested = Math.max(1, pageNum);
        int size = pageSize < 1 ? PAGE_SIZE : Math.min(pageSize, 100);
        IPage<RoomRow> raw = viewQueryMapper.selectRoomPage(
                new Page<>(requested, size), roomType, minPrice, maxPrice, status, keyword);
        return clamp(raw, requested, p -> viewQueryMapper.selectRoomPage(
                new Page<>(p, size), roomType, minPrice, maxPrice, status, keyword));
    }

    private PageView<PaymentRow> paymentPage(int pageNum, int pageSize, String status, String method) {
        int requested = Math.max(1, pageNum);
        int size = pageSize < 1 ? PAGE_SIZE : Math.min(pageSize, 100);
        IPage<PaymentRow> raw = viewQueryMapper.selectPaymentPage(new Page<>(requested, size), status, method);
        return clamp(raw, requested, p -> viewQueryMapper.selectPaymentPage(new Page<>(p, size), status, method));
    }

    private PageView<UserRow> userPage(int pageNum, int pageSize, String keyword, String role, Integer status) {
        int requested = Math.max(1, pageNum);
        int size = pageSize < 1 ? PAGE_SIZE : Math.min(pageSize, 100);
        IPage<UserRow> raw = viewQueryMapper.selectUserPage(new Page<>(requested, size), keyword, role, status);
        return clamp(raw, requested, p -> viewQueryMapper.selectUserPage(new Page<>(p, size), keyword, role, status));
    }

    /**
     * 越界页码处理：pageNum 超过总页数时回到末页重新查一次，
     * 首页点“上一页”、末页点“下一页”则由模板的禁用态拦住。
     */
    private <T> PageView<T> clamp(IPage<T> raw, int requested, LongFunction<IPage<T>> requery) {
        if (raw != null && raw.getPages() > 0 && requested > raw.getPages()) {
            raw = requery.apply(raw.getPages());
        }
        return PageView.of(raw);
    }

    /* ==================================================================
     *  聚合辅助
     * ================================================================== */

    private long countUsers(String role, Integer status) {
        return viewQueryMapper.selectUserPage(new Page<>(1, 1), null, role, status).getTotal();
    }

    /** 最近 n 天（含今天），折线图与日报表共用 */
    private List<LocalDate> lastDayList(int n) {
        List<LocalDate> list = new ArrayList<>();
        LocalDate today = LocalDate.now();
        for (int i = n - 1; i >= 0; i--) {
            list.add(today.minusDays(i));
        }
        return list;
    }

    private BigDecimal sumMoneyOn(List<PaymentRow> payments, LocalDate day) {
        String prefix = day.toString();
        BigDecimal sum = BigDecimal.ZERO;
        for (PaymentRow p : payments) {
            if ("SUCCESS".equals(p.getStatus()) && p.getPaidTime() != null
                    && p.getPaidTime().startsWith(prefix)) {
                sum = sum.add(nz(p.getAmount()));
            }
        }
        return sum;
    }

    private List<ChartData.Bar> methodBars(List<PaymentRow> payments) {
        List<String> names = new ArrayList<>();
        List<BigDecimal> values = new ArrayList<>();
        for (String method : PAY_METHODS) {
            BigDecimal sum = BigDecimal.ZERO;
            for (PaymentRow p : payments) {
                if ("SUCCESS".equals(p.getStatus()) && method.equals(p.getPayMethod())) {
                    sum = sum.add(nz(p.getAmount()));
                }
            }
            if (sum.compareTo(BigDecimal.ZERO) > 0) {
                names.add(method);
                values.add(sum);
            }
        }
        return ChartData.bars(names, values);
    }

    private List<ChartData.Bar> typeBars(List<BookingRow> bookings) {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        for (BookingRow b : bookings) {
            if (!VALID_STATUS.contains(b.getStatus())) {
                continue;
            }
            String key = b.getTypeName() == null ? "未分类" : b.getTypeName();
            map.merge(key, nz(b.getTotalPrice()), BigDecimal::add);
        }
        List<String> names = new ArrayList<>(map.keySet());
        return ChartData.bars(names, new ArrayList<>(map.values()));
    }

    private ChartData.Donut statusDonut(List<BookingRow> bookings) {
        List<String> names = new ArrayList<>();
        List<Long> counts = new ArrayList<>();
        List<String> colors = new ArrayList<>();
        for (int i = 0; i < STATUS_ORDER.size(); i++) {
            String status = STATUS_ORDER.get(i);
            long count = bookings.stream().filter(b -> status.equals(b.getStatus())).count();
            if (count > 0) {
                names.add(status);
                counts.add(count);
                colors.add(STATUS_COLORS.get(i));
            }
        }
        return ChartData.donut(names, counts, colors);
    }

    private List<TypeCard> typeCards(List<RoomRow> rooms) {
        List<TypeCard> cards = new ArrayList<>();
        for (RoomType t : roomTypeMapper.selectAllOrderByPrice()) {
            TypeCard card = new TypeCard();
            card.setId(t.getId());
            card.setName(t.getName());
            card.setPrice(t.getPrice());
            card.setBedType(t.getBedType());
            card.setImage(t.getImage());
            card.setDescription(t.getDescription());
            int total = 0;
            int free = 0;
            for (RoomRow r : rooms) {
                if (t.getId().equals(r.getTypeId())) {
                    total++;
                    if ("AVAILABLE".equals(r.getStatus())) {
                        free++;
                    }
                }
            }
            card.setRoomCount(total);
            card.setAvailableCount(free);
            cards.add(card);
        }
        return cards;
    }

    /* ==================================================================
     *  其它小工具
     * ================================================================== */

    private String act(RedirectAttributes ra, Runnable action, String okMsg, String failPrefix, String target) {
        try {
            action.run();
            ra.addFlashAttribute("msg", okMsg);
        } catch (BusinessException e) {
            ra.addFlashAttribute("errMsg", failPrefix + "：" + e.getMessage());
        } catch (Exception e) {
            log.error("页面操作异常", e);
            ra.addFlashAttribute("errMsg", failPrefix + "，请稍后重试");
        }
        return "redirect:" + target;
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static long pct(long part, long total) {
        return total == 0 ? 0 : Math.round(part * 100.0 / total);
    }

    private static String initial(String name) {
        return (name == null || name.isEmpty()) ? "云" : name.substring(0, 1);
    }

    private static String roleText(String role) {
        if ("ADMIN".equals(role)) {
            return "管理员 · 经理工作台";
        }
        if ("RECEPTIONIST".equals(role)) {
            return "前台接待";
        }
        if ("MEMBER".equals(role)) {
            return "会员";
        }
        return "游客";
    }

    /** 拼分页链接的查询串，空值自动跳过，值统一 URL 编码 */
    private static String buildQuery(String... kv) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            String v = kv[i + 1];
            if (v == null || v.isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append('&');
            }
            sb.append(kv[i]).append('=').append(enc(v));
        }
        return sb.toString();
    }

    private static String enc(String text) {
        try {
            return URLEncoder.encode(text, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return text;
        }
    }
}