package dev.noclip.backrooms.core.people;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.noclip.backrooms.core.people.Stock.Good;
import org.junit.jupiter.api.Test;

class StockTest {
	@Test
	void takesWhatIsThereAndAsksForTheScarcer() {
		Stock stock = new Stock(3, 3, 0);
		assertNull(stock.lacking());
		assertTrue(stock.take(Good.FOOD));
		assertEquals(Good.FOOD, stock.lacking());
		stock.set(Good.WATER, 0);
		assertEquals(Good.WATER, stock.lacking());
		assertFalse(stock.take(Good.WATER));
		stock.add(Good.WATER, 99);
		assertEquals(Stock.FULL, stock.count(Good.WATER));
	}
}
