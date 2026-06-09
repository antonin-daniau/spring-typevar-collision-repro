package com.example.repro;

import com.example.repro.ascore.WithCreate;
import com.example.repro.ascore.WithSimpleTextSearch;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * BUGGY controller — cumulates SEARCH (criteria = String) and CREATE (body = Item).
 *
 * <p>It inherits two default methods whose @RequestBody parameter is named {@code I}:
 * <ul>
 *   <li>{@code WithSimpleTextSearch} -> {@code WithSearch<String, Item>} : I = String</li>
 *   <li>{@code WithCreate<Item, Item>} : I = Item</li>
 * </ul>
 *
 * <p>Spring resolves the @RequestBody type of {@code create(I body)} by the type-variable
 * NAME {@code I} against the controller's type-variable map, where {@code I} got pinned to
 * {@code String} by the search hierarchy. POSTing a JSON object therefore fails with:
 * {@code Cannot deserialize value of type java.lang.String from Object value (START_OBJECT)}.
 */
@RestController
@RequestMapping("/buggy")
public class BuggyItemController
        implements WithSimpleTextSearch<Item>, WithCreate<Item, Item> {
}
