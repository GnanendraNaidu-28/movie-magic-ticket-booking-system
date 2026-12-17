package com.moviemagic.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class MovieMagicApiApplication {

  public static void main(String[] args) {
    SpringApplication.run(MovieMagicApiApplication.class, args);
  }
}
