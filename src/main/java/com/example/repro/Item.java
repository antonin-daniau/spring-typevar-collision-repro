package com.example.repro;

/** Trivial entity used as the @RequestBody for create. */
public class Item {
    private String name;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }
}
