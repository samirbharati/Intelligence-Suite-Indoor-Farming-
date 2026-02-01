package com.indoorfarming;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@SpringBootApplication
@EnableJpaAuditing
public class IndoorFarmingSuiteApplication {

	public static void main(String[] args) {
		SpringApplication.run(IndoorFarmingSuiteApplication.class, args);
	}

}
