 package com.ht.cloud.vo;

import java.io.Serializable;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
 @EqualsAndHashCode(callSuper = false)
 public class InsertInstructionVo implements Serializable {

     private static final long serialVersionUID = 1L;


     /**
      * 指令ID
      */
     private Long id;

     private Integer sendType;
     
     private InsertInsCustomBlockVo dataBlock;
 }