CREATE DATABASE chat_db;
USE chat_db;

CREATE TABLE users (
    id VARCHAR(50) PRIMARY KEY,
    password VARCHAR(100) NOT NULL,
    nickname VARCHAR(50) NOT NULL
);