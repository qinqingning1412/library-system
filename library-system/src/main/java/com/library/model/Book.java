package com.library.model;

public class Book {
    private int id;
    private String title;
    private String author;
    private int stock;

    // 构造函数、getter、setter
    public Book(int id, String title, String author, int stock) {
        this.id = id; this.title = title; this.author = author; this.stock = stock;
    }
    public int getId() { return id; }
    public String getTitle() { return title; }
    public String getAuthor() { return author; }
    public int getStock() { return stock; }
}