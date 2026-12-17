package com.moviemagic.api.config;

import com.moviemagic.api.entity.SnackCategoryEntity;
import com.moviemagic.api.entity.SnackEntity;
import com.moviemagic.api.repository.SnackCategoryRepository;
import com.moviemagic.api.repository.SnackRepository;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(2)
public class SnackSeeder implements CommandLineRunner {

  private static final Logger log = LoggerFactory.getLogger(SnackSeeder.class);

  private final SnackCategoryRepository categoryRepository;
  private final SnackRepository snackRepository;

  public SnackSeeder(
      SnackCategoryRepository categoryRepository, SnackRepository snackRepository) {
    this.categoryRepository = categoryRepository;
    this.snackRepository = snackRepository;
  }

  @Override
  public void run(String... args) {
    seedCategories();
    seedSnacks();
  }

  private void seedCategories() {
    List<SnackCategoryEntity> categories =
        List.of(
            cat("popcorn", "Popcorn", "Freshly popped theatre classics & gourmet tubs", 1),
            cat("beverages", "Beverages", "Chilled fountain drinks, sodas & bottled water", 2),
            cat("snacks", "Snacks", "Crispy fries, loaded nachos, sandwiches & burgers", 3),
            cat("pizza", "Pizza", "Hot stone-baked pizzas fresh from the oven", 4),
            cat("combos", "Combos", "Curated cinema meal bundles with instant savings", 5));

    int added = 0;
    for (SnackCategoryEntity category : categories) {
      if (!categoryRepository.existsById(category.getId())) {
        categoryRepository.save(category);
        added++;
      }
    }
    log.info("Snack category sync complete: added={}, total={}", added, categoryRepository.count());
  }

  private void seedSnacks() {
    List<SnackEntity> items =
        List.of(
            // Popcorn
            snack(
                "snk-pop-01",
                "popcorn",
                "Classic Salted Popcorn",
                "Light, airy kernels popped in golden oil with classic sea salt seasoning.",
                180,
                "images/snacks/classic-popcorn.jpg",
                true,
                true,
                "Bestseller",
                "Regular 180g",
                1),
            snack(
                "snk-pop-02",
                "popcorn",
                "Butter Popcorn",
                "Warm theatre-style popcorn tossed in rich melted creamery butter.",
                210,
                "images/snacks/classic-popcorn.jpg",
                true,
                true,
                "Classic Hit",
                "Medium 220g",
                2),
            snack(
                "snk-pop-03",
                "popcorn",
                "Cheese Popcorn",
                "Crunchy golden popcorn coated in sharp aged cheddar seasoning.",
                230,
                "images/snacks/cheese-caramel-popcorn.jpg",
                true,
                false,
                "Fan Favourite",
                "Medium 220g",
                3),
            snack(
                "snk-pop-04",
                "popcorn",
                "Caramel Popcorn",
                "Hand-kettle glazed popcorn coated in rich amber butter caramel.",
                240,
                "images/snacks/cheese-caramel-popcorn.jpg",
                true,
                false,
                "Sweet Crunch",
                "Medium 230g",
                4),
            snack(
                "snk-pop-05",
                "popcorn",
                "Large Family Popcorn",
                "Jumbo sharing tub of freshly popped salted or buttered theatre popcorn.",
                360,
                "images/snacks/classic-popcorn.jpg",
                true,
                true,
                "Sharing Tub",
                "Jumbo 400g",
                5),

            // Beverages
            snack(
                "snk-bev-01",
                "beverages",
                "Coca-Cola",
                "Ice-cold sparkling Coca-Cola served crisp with chilled ice.",
                100,
                "images/snacks/cola-drinks.jpg",
                true,
                true,
                "Chilled",
                "Large 450 ml",
                6),
            snack(
                "snk-bev-02",
                "beverages",
                "Pepsi",
                "Refreshing fountain Pepsi poured icy cold in an insulated cinema cup.",
                100,
                "images/snacks/cola-drinks.jpg",
                true,
                false,
                "Ice Cold",
                "Large 450 ml",
                7),
            snack(
                "snk-bev-03",
                "beverages",
                "Sprite",
                "Crisp, clear lemon-lime soda fizz served over crystal ice.",
                100,
                "images/snacks/lime-water-drinks.jpg",
                true,
                false,
                "Refreshing",
                "Large 450 ml",
                8),
            snack(
                "snk-bev-04",
                "beverages",
                "Fresh Lime Soda",
                "Sparkling chilled soda muddled with tangy fresh lime juice & mint.",
                120,
                "images/snacks/lime-water-drinks.jpg",
                true,
                true,
                "House Fresh",
                "400 ml Glass",
                9),
            snack(
                "snk-bev-05",
                "beverages",
                "Mineral Water",
                "Chilled sealed natural mineral drinking water bottle.",
                40,
                "images/snacks/lime-water-drinks.jpg",
                true,
                false,
                "Sealed Bottle",
                "750 ml",
                10),

            // Snacks
            snack(
                "snk-snk-01",
                "snacks",
                "French Fries",
                "Crispy golden skin-on potato fries dusted with sea salt & peri-peri dip.",
                140,
                "images/snacks/fries-nachos.jpg",
                true,
                false,
                "Hot & Crispy",
                "180g Serve",
                11),
            snack(
                "snk-snk-02",
                "snacks",
                "Nachos with Cheese",
                "Crunchy stone-ground corn nachos served with warm cheddar sauce & jalapenos.",
                150,
                "images/snacks/fries-nachos.jpg",
                true,
                true,
                "Bestseller",
                "160g + Dip",
                12),
            snack(
                "snk-snk-03",
                "snacks",
                "Veg Sandwich",
                "Toasted multigrain club sandwich layered with spiced veggies, cheese & mint mayo.",
                160,
                "images/snacks/burgers-sandwich.jpg",
                true,
                false,
                "Fresh Grill",
                "2 Cut Halves",
                13),
            snack(
                "snk-snk-04",
                "snacks",
                "Chicken Burger",
                "Crispy herb-spiced chicken fillet with melted cheddar and smoky slaw on brioche.",
                220,
                "images/snacks/burgers-sandwich.jpg",
                false,
                true,
                "Chef Special",
                "Single Patty",
                14),
            snack(
                "snk-snk-05",
                "snacks",
                "Veg Burger",
                "Golden crispy veg & herb patty with melted cheese, lettuce, and house sauce.",
                180,
                "images/snacks/burgers-sandwich.jpg",
                true,
                false,
                "Popular Bite",
                "Single Patty",
                15),

            // Pizza
            snack(
                "snk-piz-01",
                "pizza",
                "Margherita Pizza",
                "Classic hand-stretched crust topped with San Marzano tomato sauce, mozzarella & basil.",
                240,
                "images/snacks/pizza.jpg",
                true,
                true,
                "Oven Fresh",
                "8-inch Personal",
                16),
            snack(
                "snk-piz-02",
                "pizza",
                "Cheese Pizza",
                "Extra-molten blend of mozzarella, cheddar & herb butter on crisp baked dough.",
                270,
                "images/snacks/pizza.jpg",
                true,
                false,
                "Extra Cheese",
                "8-inch Personal",
                17),
            snack(
                "snk-piz-03",
                "pizza",
                "Veg Supreme Pizza",
                "Loaded with roasted bell peppers, sweet corn, black olives, onions & mozzarella.",
                310,
                "images/snacks/pizza.jpg",
                true,
                true,
                "Loaded Crust",
                "8-inch Personal",
                18),

            // Combos
            snack(
                "snk-cmb-01",
                "combos",
                "Popcorn + Coca-Cola",
                "Regular Classic Salted Popcorn paired with an ice-cold Large Coca-Cola.",
                250,
                "images/snacks/cinema-combo.jpg",
                true,
                true,
                "Save ₹30",
                "Combo for 1",
                19),
            snack(
                "snk-cmb-02",
                "combos",
                "Large Popcorn + 2 Drinks",
                "Jumbo Family Popcorn tub paired with two chilled 450 ml fountain drinks.",
                460,
                "images/snacks/cinema-combo.jpg",
                true,
                true,
                "Couple Combo",
                "Serves 2",
                20),
            snack(
                "snk-cmb-03",
                "combos",
                "Nachos + Coca-Cola",
                "Cheesy cinema nachos with jalapenos paired with an icy Large Coca-Cola.",
                220,
                "images/snacks/cinema-combo.jpg",
                true,
                false,
                "Save ₹30",
                "Combo for 1",
                21),
            snack(
                "snk-cmb-04",
                "combos",
                "Burger + Fries + Drink",
                "Choice of Veg Burger with crispy French Fries and a chilled Coca-Cola.",
                340,
                "images/snacks/cinema-combo.jpg",
                true,
                true,
                "Full Meal",
                "Save ₹80",
                22),
            snack(
                "snk-cmb-05",
                "combos",
                "Family Movie Combo",
                "Large Family Popcorn, Nachos with Cheese, Veg Supreme Pizza & 4 Chilled Drinks.",
                690,
                "images/snacks/cinema-combo.jpg",
                true,
                true,
                "Best Value",
                "Serves 3-4",
                23));

    int added = 0;
    for (SnackEntity item : items) {
      if (!snackRepository.existsById(item.getId())) {
        snackRepository.save(item);
        added++;
      }
    }
    log.info("Snack catalog sync complete: added={}, total={}", added, snackRepository.count());
  }

  private SnackCategoryEntity cat(String id, String name, String tagline, int order) {
    SnackCategoryEntity c = new SnackCategoryEntity();
    c.setId(id);
    c.setName(name);
    c.setTagline(tagline);
    c.setDisplayOrder(order);
    return c;
  }

  private SnackEntity snack(
      String id,
      String categoryId,
      String name,
      String description,
      int price,
      String imageUrl,
      boolean veg,
      boolean popular,
      String badge,
      String servingInfo,
      int displayOrder) {
    SnackEntity s = new SnackEntity();
    s.setId(id);
    s.setCategoryId(categoryId);
    s.setName(name);
    s.setDescription(description);
    s.setPrice(price);
    s.setImageUrl(imageUrl);
    s.setFallbackImageUrl("images/snacks/fallback-snack.svg");
    s.setVeg(veg);
    s.setAvailable(true);
    s.setPopular(popular);
    s.setBadge(badge);
    s.setServingInfo(servingInfo);
    s.setDisplayOrder(displayOrder);
    return s;
  }
}
