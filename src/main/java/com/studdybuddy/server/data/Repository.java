package com.studdybuddy.server.data;

public interface Repository<T> {
    T findById(long id);
    T insert(T entity);
    T update(T entity);
    T delete(T entity);
}
