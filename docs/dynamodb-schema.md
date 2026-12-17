# MOVIE MAGIC — Amazon DynamoDB Schema & Access Patterns

All 12 tables use **PAY_PER_REQUEST** billing and avoid full table scans by querying primary keys or Global Secondary Indexes (GSIs).

| # | Table Name | Partition Key (PK) | Sort Key (SK) | Global Secondary Indexes (GSIs) | TTL Attribute | Primary Query Patterns |
|---|------------|-------------------|---------------|---------------------------------|---------------|------------------------|
| 1 | `MovieMagic_Users` | `userId` (S) | — | `EmailIndex` (PK: `email`) | — | Lookup user by ID or email |
| 2 | `MovieMagic_Movies` | `movieId` (S) | — | `StatusReleaseDateIndex` (PK: `status`, SK: `releaseDate`) | — | Fetch `now_showing` or `upcoming` sorted by release date |
| 3 | `MovieMagic_Theatres` | `theatreId` (S) | — | `CityIndex` (PK: `city`, SK: `theatreId`) | — | List all theatres in selected city |
| 4 | `MovieMagic_Showtimes` | `showtimeKey` (S) | — | `MovieDateIndex` (PK: `movieId`, SK: `showDate`) | — | Query showtimes for movie & date |
| 5 | `MovieMagic_Seats` | `showtimeKey` (S) | `seatId` (S) | — | `ttlEpoch` (N) | Query showtime seats; conditional write prevents double booking; TTL auto-expires holds |
| 6 | `MovieMagic_Bookings` | `bookingDraftId` (S) | — | `UserBookingsIndex` (PK: `userId`, SK: `createdAt`) | `holdTtlEpoch` (N) | Customer booking history; atomic `TransactWriteItems` on confirm |
| 7 | `MovieMagic_BookingItems` | `bookingDraftId` (S) | `itemId` (S) | — | — | Seat & snack line items per booking |
| 8 | `MovieMagic_SnackProducts` | `snackId` (S) | — | `CategoryOrderIndex` (PK: `categoryId`, SK: `displayOrder`) | — | Category-filtered menu sorted by display order |
| 9 | `MovieMagic_SnackOrders` | `bookingDraftId` (S) | — | — | — | Fetch snack cart attached to booking draft |
| 10 | `MovieMagic_Payments` | `paymentReference` (S) | — | `RazorpayOrderIndex` (PK: `razorpayOrderId`) | — | Lookup payment during Razorpay callback & webhook |
| 11 | `MovieMagic_Notifications` | `notificationId` (S) | — | `TopicCreatedAtIndex` (PK: `topic`, SK: `createdAt`) | — | Notification history & SNS delivery audit |
| 12 | `MovieMagic_AdminUsers` | `adminId` (S) | — | `UsernameIndex` (PK: `username`) | — | Admin login & `mustChangePassword` enforcement |

## Concurrency & Double-Booking Prevention

Seat holds in `DynamoDbBookingStore.putConditionalSeatHolds(...)` use DynamoDB `TransactWriteItems` with:

```text
ConditionExpression: attribute_not_exists(seatId) OR #st = :released OR ttlEpoch < :now
```

Payment confirmation executes an atomic `TransactWriteItems` across `MovieMagic_Bookings` (marking `status = CONFIRMED` and removing `holdTtlEpoch`) and `MovieMagic_Seats` (marking `status = BOOKED` and removing `ttlEpoch`).
