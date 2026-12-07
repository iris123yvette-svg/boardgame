package org.example.sbdemoc.view.model;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 房型卡片（用户端首页）。
 *
 * <p>RoomType 实体只有 id / name / price / bedType / image / description，
 * 卡片上的“几间可订”“共几间”需要按房间表汇总，因此单独建视图模型。</p>
 */
@Data
public class TypeCard implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String name;
    private BigDecimal price;
    private String bedType;
    private String image;
    private String description;
    /** 该房型下状态为 AVAILABLE 的房间数 */
    private Integer availableCount = 0;
    /** 该房型下房间总数 */
    private Integer roomCount = 0;
}