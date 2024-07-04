package com.ht.cloud.utils;

import cn.hutool.core.util.CharsetUtil;
import cn.hutool.crypto.Mode;
import cn.hutool.crypto.Padding;
import cn.hutool.crypto.symmetric.AES;
import lombok.extern.slf4j.Slf4j;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;

@Slf4j
public class AESUtil {

    private static final AES aes = new AES(Mode.CTS, Padding.PKCS5Padding, "ubel8jpvtczje5x9".getBytes(), "o06gksqda3rwhd02".getBytes());

    /**
     * 加密
     * @param content
     * @return
     */
   public static  String encrypt(String content){
       return aes.encryptHex(content).toUpperCase();
   }

    /**
     * 解密
     * @param content
     * @return
     */
    public static String decrypt(String content) {
        try {
            return aes.decryptStr(content, CharsetUtil.CHARSET_UTF_8);
        } catch (Exception e) {
            log.info("解密错误，原字符串返回 {}", content);
        }
        return content;
    }

    public static String aesCbcNoPaddingEncrypt(String key, String plainText) throws Exception {
        byte[] plainTextBytes = HexUtil.hexToBytes(plainText.toUpperCase());
        byte[] encryptedBytes = aesCbcNoPaddingEncrypt(key, plainTextBytes);
        StringBuilder sb = new StringBuilder();
        for (byte b : encryptedBytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString().toUpperCase();
    }

    public static byte[] aesCbcNoPaddingEncrypt(String key, byte[] plainTextBytes) throws Exception {
        SecretKeySpec keySpec = new SecretKeySpec(HexUtil.hexToBytes(key.toUpperCase()), "AES");
        Cipher cipher = Cipher.getInstance("AES/ECB/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, keySpec);
        return cipher.doFinal(plainTextBytes);
    }

    public static String aesCbcNoPaddingDecrypt(String key, String plainText) throws Exception {
        SecretKeySpec keySpec = new SecretKeySpec(HexUtil.hexToBytes(key.toUpperCase()), "AES");
        byte[] plainTextBytes = HexUtil.hexToBytes(plainText.toUpperCase());
        Cipher cipher = Cipher.getInstance("AES/ECB/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, keySpec);
        byte[] encryptedBytes = cipher.doFinal(plainTextBytes);
        StringBuilder sb = new StringBuilder();
        for (byte b : encryptedBytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString().toUpperCase();
    }

    public static void main(String[] args) throws Exception {
        aesCbcNoPaddingDecrypt("2b7e151628aed2a6abf7158809cf4f3c", "3ad77bb40d7a3660a89ecaf32466ef97");
    }


}
