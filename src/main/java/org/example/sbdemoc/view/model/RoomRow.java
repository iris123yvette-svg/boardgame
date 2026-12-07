package org.example.sbdemoc.view.model;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 房间卡片/列表行（视图层只读模型）。
 *
 * <p>房间表本身没有房型名、价格、图片、床型、描述，需要联查 room_type。
 * 用户端房型卡片直接复用该模型（typeId 用于筛选，availableCount 由 PageController 汇总）。</p>
 */
@Data
public class RoomRow implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String roomNo;
    private Long typeId;
    private String typeName;
    private BigDecimal price;
    private Integer floor;
    private String status;
    /** 房型图片，来自 room_type.image，形如 /img/room/standard-twin.jpg */
    private String image;
    private String bedType;
    private String description;
}