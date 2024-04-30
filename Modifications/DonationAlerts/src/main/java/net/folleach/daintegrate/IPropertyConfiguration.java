package net.folleach.daintegrate;

import net.folleach.daintegrate.autocompete.IAutocomplete;

public interface IPropertyConfiguration {
    <T> IPropertyConfiguration addAutocomplete(IAutocomplete<T> autocomplete, String fieldName);
}
