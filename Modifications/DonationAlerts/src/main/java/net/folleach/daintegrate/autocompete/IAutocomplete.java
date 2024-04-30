package net.folleach.daintegrate.autocompete;

public interface IAutocomplete<T> {
    T[] complete(T input);
}
