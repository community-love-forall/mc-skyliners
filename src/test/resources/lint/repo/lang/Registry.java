class Registry {
    Object kept = BLOCKS.registerBlock("kept_block", Block::new);
    Object missing = BLOCKS.registerBlock("missing_block", Block::new);
    Object keptItem = ITEMS.registerSimpleBlockItem("kept_block", KEPT);
    Object door = ITEMS.register("door_item", DoorItem::new);
    Object missingItem = ITEMS.register("missing_item", Item::new);
    Object entity = ENTITY_TYPES.register("missing_entity", Entity::new);
}
