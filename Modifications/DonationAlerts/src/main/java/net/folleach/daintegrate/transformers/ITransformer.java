package net.folleach.daintegrate.transformers;

public interface ITransformer<TFrom, TTo> {
    TTo transform(TFrom input);
}
