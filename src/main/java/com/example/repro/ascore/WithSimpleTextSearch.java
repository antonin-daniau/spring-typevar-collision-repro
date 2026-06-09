package com.example.repro.ascore;

/**
 * AsCore-like convenience interface: a search whose criteria is a plain {@code String}.
 * This is what binds the type variable {@code I} of {@link WithSearch} to {@code String}.
 */
public interface WithSimpleTextSearch<O> extends WithSearch<String, O> {
}
