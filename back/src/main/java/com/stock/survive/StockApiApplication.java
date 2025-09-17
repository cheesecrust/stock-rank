package com.stock.survive;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class StockApiApplication {
  public static void main(String[] args) {
    // ==== EnvDebug (임시 디버그: 실행 디렉터리와 JWT_SECRET 가시화) ====
    try {
      String cwd = java.nio.file.Paths.get("").toAbsolutePath().toString();
      String envJwt = System.getenv("JWT_SECRET");
      String sysJwt = System.getProperty("JWT_SECRET");
      System.out.println("[EnvDebug] CWD=" + cwd);
      System.out.println("[EnvDebug] back/.env exists=" + java.nio.file.Files.exists(java.nio.file.Paths.get("back/.env")));
      System.out.println("[EnvDebug] ./.env exists=" + java.nio.file.Files.exists(java.nio.file.Paths.get(".env")));
      System.out.println("[EnvDebug] env.JWT_SECRET present=" + (envJwt != null) + ", length=" + (envJwt == null ? 0 : envJwt.length()));
      System.out.println("[EnvDebug] sysprop.JWT_SECRET present=" + (sysJwt != null) + ", length=" + (sysJwt == null ? 0 : sysJwt.length()));
    } catch (Exception ignore) {}
    // ==============================================================
    SpringApplication.run(StockApiApplication.class, args);
  }
}
