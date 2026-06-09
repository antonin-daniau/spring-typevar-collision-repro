package com.example.repro;

import com.example.repro.ascore.WithCreate;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * CONTROL controller — CREATE only, no search.
 *
 * <p>There is no competing {@code I} type variable in its hierarchy, so Spring resolves the
 * @RequestBody of {@code create(I body)} to {@code Item} and deserialization works.
 * This mirrors the bug report: "Une autre entité (sans recherche) s'update sans problème."
 */
@RestController
@RequestMapping("/ok")
public class OkItemController implements WithCreate<Item, Item> {
}
