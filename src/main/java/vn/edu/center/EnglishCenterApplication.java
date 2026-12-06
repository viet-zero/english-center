package vn.edu.center;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class EnglishCenterApplication {

	public static void main(String[] args) {
		SpringApplication.run(EnglishCenterApplication.class, args);
	}

}
