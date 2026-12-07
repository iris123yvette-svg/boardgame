package org.example.sbdemoc.view;

import com.baomidou.mybatisplus.core.metadata.IPage;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 分页视图对象（分工三 · M3）。
 *
 * <p>后端分页返回的是 MyBatis-Plus 的 IPage，字段名是 records / total / size / current / pages，
 * 而模板分页组件约定的是 list / total / pageNum / pageSize / pages / hasPrev / hasNext / pageNumbers。
 * 两者字段名对不上，直接塞进页面就会显示“共 0 条”。这里做一层适配，不修改②号的 Mapper 与④号的分页逻辑。</p>
 *
 * <p>同时解决任务书要求的“首页、末页、越界页码处理正确”：
 * pageNum 小于 1 归一到 1，大于总页数归一到末页（由调用方重新查一次），
 * hasPrev / hasNext 直接给布尔值，模板据此把禁用的按钮渲染成不可点击的 span。</p>
 *
 * @param <T> 列表元素类型
 */
public class PageView<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 当前页数据 */
    private List<T> list = Collections.emptyList();
    /** 总条数 */
    private long total;
    /** 当前页码，从 1 开始 */
    private long pageNum = 1;
    /** 每页条数 */
    private long pageSize = 5;
    /** 总页数 */
    private long pages;
    /** 是否有上一页 */
    private boolean hasPrev;
    /** 是否有下一页 */
    private boolean hasNext;
    /** 页码窗口，最多 5 个 */
    private List<Long> pageNumbers = Collections.emptyList();

    public static <T> PageView<T> of(IPage<T> page) {
        PageView<T> v = new PageView<>();
        if (page == null) {
            return v;
        }
        v.list = page.getRecords() == null ? Collections.<T>emptyList() : page.getRecords();
        v.total = page.getTotal();
        v.pageSize = page.getSize() <= 0 ? 5 : page.getSize();
        v.pages = page.getPages();
        long current = page.getCurrent() <= 0 ? 1 : page.getCurrent();
        v.pageNum = current;
        v.hasPrev = current > 1;
        v.hasNext = current < v.pages;
        v.pageNumbers = window(current, v.pages);
        return v;
    }

    /** 空页：用于列表确实没有数据的情况 */
    public static <T> PageView<T> empty(long pageSize) {
        PageView<T> v = new PageView<>();
        v.pageSize = pageSize <= 0 ? 5 : pageSize;
        return v;
    }

    /** 页码窗口：当前页居中，最多 5 个，且不越出 1..pages */
    private static List<Long> window(long current, long pages) {
        List<Long> numbers = new ArrayList<>();
        if (pages <= 0) {
            return numbers;
        }
        long start = Math.max(1, current - 2);
        long end = Math.min(pages, start + 4);
        start = Math.max(1, end - 4);
        for (long i = start; i <= end; i++) {
            numbers.add(i);
        }
        return numbers;
    }

    public List<T> getList() {
        return list;
    }

    public long getTotal() {
        return total;
    }

    public long getPageNum() {
        return pageNum;
    }

    public long getPageSize() {
        return pageSize;
    }

    public long getPages() {
        return pages;
    }

    public boolean isHasPrev() {
        return hasPrev;
    }

    public boolean isHasNext() {
        return hasNext;
    }

    public List<Long> getPageNumbers() {
        return pageNumbers;
    }
}