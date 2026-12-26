package ru.habr.hibernate.example;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Main {

    private static final Logger log = LoggerFactory.getLogger("APP");

    public static void main(String[] args) {
        new HabrApplication().run();
    }
}