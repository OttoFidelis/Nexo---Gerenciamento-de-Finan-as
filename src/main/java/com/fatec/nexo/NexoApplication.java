package com.fatec.nexo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import io.github.cdimascio.dotenv.Dotenv;
import io.github.cdimascio.dotenv.DotenvException;

@SpringBootApplication
public class NexoApplication {

    public static void main(String[] args) {
        try {
            Dotenv dotenv = Dotenv.load();
            dotenv.entries().forEach(entry -> {
                System.setProperty(entry.getKey(), entry.getValue());
            });
            System.out.println(".env carregado com sucesso.");
        } catch (DotenvException e) {
            System.out.println(".env não encontrado, seguindo sem carregar variáveis locais.");
        }
        SpringApplication.run(NexoApplication.class, args);
        System.out.println("\nNEXO iniciado com sucesso! Use o link http://localhost:8080 para acessar a página inicial do site.");
    }

}