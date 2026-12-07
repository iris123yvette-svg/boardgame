/* ============================================================
   云栖酒店管理系统 · 公共交互脚本
   视图与前端工程师（分工三）
   提供：模态框开关、二次确认提交、天数自动计算、提示条自动消失
   ============================================================ */

(function () {
    'use strict';

    /** 打开模态框 */
    window.openModal = function (id) {
        var el = document.getElementById(id);
        if (el) {
            el.classList.add('show');
            document.body.style.overflow = 'hidden';
            var first = el.querySelector('input:not([type=hidden]), select, textarea');
            if (first) { setTimeout(function () { first.focus(); }, 60); }
        }
    };

    /** 关闭模态框 */
    window.closeModal = function (id) {
        var el = document.getElementById(id);
        if (el) {
            el.classList.remove('show');
        }
        document.body.style.overflow = '';
    };

    /** 点击遮罩关闭 */
    document.addEventListener('click', function (e) {
        if (e.target.classList && e.target.classList.contains('modal-mask')) {
            closeModal(e.target.id);
            document.body.style.overflow = '';
        }
    });

    /** ESC 关闭 */
    document.addEventListener('keydown', function (e) {
        if (e.key === 'Escape') {
            var opened = document.querySelectorAll('.modal-mask.show');
            for (var i = 0; i < opened.length; i++) {
                closeModal(opened[i].id);
            }
        }
    });

    /**
     * 通用二次确认弹窗（替代浏览器原生 confirm，非阻塞）
     * askConfirm(message, onOk, title)
     */
    window.askConfirm = function (message, onOk, title) {
        var mask = document.getElementById('confirmModal');
        if (!mask) {                       // 兜底：弹窗不在页面上时退回原生 confirm
            if (window.confirm(message || '确定执行该操作吗？')) { onOk(); }
            return;
        }
        var text = document.getElementById('confirmText');
        var ok = document.getElementById('confirmOk');
        var close = mask.querySelector('.close');
        if (text) { text.textContent = message || '确定执行该操作吗？'; }
        var head = mask.querySelector('.modal-head h3');
        if (head && title) { head.textContent = title; }

        var handler = function () {
            ok.removeEventListener('click', handler);
            closeModal('confirmModal');
            if (typeof onOk === 'function') { onOk(); }
        };
        ok.addEventListener('click', handler);
        openModal('confirmModal');
        setTimeout(function () { if (ok) { ok.focus(); } }, 60);
    };

    /**
     * 二次确认后提交表单（表单里写 onclick="return confirmSubmit(this.form, '提示语')"）
     * 返回 false 阻止默认提交，确认后再 form.submit()
     */
    window.confirmSubmit = function (form, message) {
        askConfirm(message, function () { form.submit(); });
        return false;
    };

    /**
     * 根据入住 / 退房日期自动算晚数并写入隐藏域
     * 用法：calcNights('checkIn', 'checkOut', 'nights')
     */
    window.calcNights = function (inId, outId, nightsId) {
        var checkIn = document.getElementById(inId);
        var checkOut = document.getElementById(outId);
        var nights = document.getElementById(nightsId);
        if (!checkIn || !checkOut || !nights) { return; }

        var a = new Date(checkIn.value);
        var b = new Date(checkOut.value);
        if (isNaN(a.getTime()) || isNaN(b.getTime())) {
            nights.value = '';
            return;
        }
        var days = Math.round((b - a) / 86400000);
        nights.value = days > 0 ? days : '';

        var tips = document.getElementById('nightsTip');
        if (tips) {
            tips.textContent = days > 0 ? ('共 ' + days + ' 晚') : '退房日期需晚于入住日期';
        }
    };

    /** 提示条 3 秒后淡出 */
    window.addEventListener('DOMContentLoaded', function () {
        var flash = document.querySelector('.flash');
        if (flash) {
            setTimeout(function () {
                flash.style.transition = 'opacity .4s';
                flash.style.opacity = '0';
                setTimeout(function () { flash.style.display = 'none'; }, 420);
            }, 3000);
        }
    });
})();