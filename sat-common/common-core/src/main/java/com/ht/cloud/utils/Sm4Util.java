package com.ht.cloud.utils;

import lombok.extern.slf4j.Slf4j;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.util.encoders.Hex;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.Security;
import java.util.Base64;

@Slf4j
public class Sm4Util {

    // 128位密钥
    private static String key = "27130672167184321641971891021038";
    private static String ivString = "79507533407443081726987757583583";
    private static byte[] keyBytes = Hex.decode(key);
    private static SecretKeySpec secretKeySpec = new SecretKeySpec(keyBytes, "SM4");
    private static byte[] iv = Hex.decode(ivString);
    private static Cipher cipher;

    static {
        Security.addProvider(new BouncyCastleProvider());
        try {
            cipher = Cipher.getInstance("SM4/CBC/PKCS5Padding", "BC");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static String encrypt(String content) {
        try {
            cipher.init(Cipher.ENCRYPT_MODE, secretKeySpec, new IvParameterSpec(iv));
            return Base64.getEncoder().encodeToString(cipher.doFinal(content.getBytes()));
        } catch (Exception e) {
            log.error("加密错误 {}", content, e);
        }
        return content;
    }

    public static String decrypt(String content) {
        try {
            cipher.init(Cipher.DECRYPT_MODE, secretKeySpec, new IvParameterSpec(iv));
            return new String(cipher.doFinal(Base64.getDecoder().decode(content)));
        } catch (Exception e) {
            log.error("解密错误，原字符串返回 {}", content);
        }
        return null;
    }

    public static void main(String[] args) throws Exception {
        // 128位密钥
        String plaintext = "Hello, SM4!";
        String encryptedText = encrypt(plaintext);
        System.out.println("加密后的数据 Text: " + encrypt(plaintext));
        System.out.println("解密后的数据：" + decrypt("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"));
    }


}
