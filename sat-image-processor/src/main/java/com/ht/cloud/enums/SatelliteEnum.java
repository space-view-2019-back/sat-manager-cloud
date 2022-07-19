package com.ht.cloud.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
public enum SatelliteEnum {

    XMU1("XMU1"),
    HN01("HN01"),
    HN02("HN02");

    private String code;

}
