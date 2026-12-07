package org.example.sbdemoc.view.model;

import lombok.Data;

import java.io.Serializable;

/**
 * 账号列表行（视图层只读模型）。
 * <p>手机号在模板里统一走 ${@dict.phone(...)} 脱敏，不直接展示明文。</p>
 */
@Data
public class UserRow implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String username;
    private String realName;
    private String role;
    private String phone;
    private Integer status;
}