/**
 * MOVIE MAGIC - Phase 7 Payment & Razorpay Test Mode Controller
 * ---------------------------------------------------------------------------
 * Handles:
 * - Resolving bookingDraftId from URL or sessionStorage (`movieMagic_pendingBooking`)
 * - Fetching live booking status & Razorpay public config (`rzp_test_*` only)
 * - Creating Razorpay orders on the Spring Boot backend
 * - Launching Razorpay Test Checkout & submitting signatures to `/payments/verify`
 * - Handling failure, hold expiry countdown, and cancelling/releasing seat holds
 * - Never storing or reading payment secret keys in frontend JavaScript
 */
(function () {
  const PENDING_BOOKING_KEY = 'movieMagic_pendingBooking';
  const apiClient = window.MovieMagicApiClient;
  const movieStore = window.MovieMagicMovieStore;
  const ui = window.MovieMagicUI;

  let activeDraft = null;
  let paymentConfig = null;
  let countdownInterval = null;
  let activeOrderId = null;

  // DOM Elements
  const bannerEl = document.getElementById('paymentGatewayBanner');
  const bannerTextEl = document.getElementById('paymentGatewayBannerText');

  const stateLoadingEl = document.getElementById('stateLoading');
  const statePendingEl = document.getElementById('statePending');
  const stateSuccessEl = document.getElementById('stateSuccess');
  const stateFailedEl = document.getElementById('stateFailed');
  const stateExpiredEl = document.getElementById('stateExpired');

  const holdCountdownTextEl = document.getElementById('holdCountdownText');
  const paymentInlineAlertEl = document.getElementById('paymentInlineAlert');
  const rzpKeyPreviewEl = document.getElementById('rzpKeyPreview');
  const gatewayUnconfiguredBoxEl = document.getElementById('gatewayUnconfiguredBox');
  const payWithRazorpayBtn = document.getElementById('payWithRazorpayBtn');
  const refreshBookingStatusBtn = document.getElementById('refreshBookingStatusBtn');
  const cancelAndReleaseBtn = document.getElementById('cancelAndReleaseBtn');

  const backToSnacksLinkEl = document.getElementById('backToSnacksLink');
  const summaryStatusPillEl = document.getElementById('summaryStatusPill');
  const summaryDraftIdEl = document.getElementById('summaryDraftId');
  const summaryMovieTitleEl = document.getElementById('summaryMovieTitle');
  const summaryTheatreNameEl = document.getElementById('summaryTheatreName');
  const summaryDateShowtimeEl = document.getElementById('summaryDateShowtime');
  const summarySeatsEl = document.getElementById('summarySeats');
  const summarySnacksListEl = document.getElementById('summarySnacksList');
  const summaryTicketAmountEl = document.getElementById('summaryTicketAmount');
  const summarySnacksAmountEl = document.getElementById('summarySnacksAmount');
  const summaryFeesAmountEl = document.getElementById('summaryFeesAmount');
  const summaryTotalAmountEl = document.getElementById('summaryTotalAmount');

  const successDetailsGridEl = document.getElementById('successDetailsGrid');
  const failedReasonTextEl = document.getElementById('failedReasonText');
  const retryPaymentBtn = document.getElementById('retryPaymentBtn');
  const expiredStatusPillEl = document.getElementById('expiredStatusPill');
  const expiredTitleEl = document.getElementById('expiredTitle');
  const expiredSubtitleEl = document.getElementById('expiredSubtitle');

  function notify(msg) {
    if (ui && typeof ui.showToast === 'function') {
      ui.showToast(msg);
    }
  }

  function formatCurrency(amount) {
    return `₹${Number(amount || 0).toLocaleString('en-IN')}`;
  }

  function showOnlySection(sectionName) {
    stateLoadingEl.hidden = sectionName !== 'loading';
    statePendingEl.hidden = sectionName !== 'pending';
    stateSuccessEl.hidden = sectionName !== 'success';
    stateFailedEl.hidden = sectionName !== 'failed';
    stateExpiredEl.hidden = sectionName !== 'expired';
  }

  function showInlineAlert(msg) {
    if (!paymentInlineAlertEl) return;
    paymentInlineAlertEl.textContent = msg;
    paymentInlineAlertEl.hidden = false;
  }

  function clearInlineAlert() {
    if (!paymentInlineAlertEl) return;
    paymentInlineAlertEl.hidden = true;
    paymentInlineAlertEl.textContent = '';
  }

  function readSessionDraft() {
    try {
      const raw = sessionStorage.getItem(PENDING_BOOKING_KEY);
      return raw ? JSON.parse(raw) : null;
    } catch {
      return null;
    }
  }

  function resolveMovieTitle(movieId, fallbackDraft) {
    if (fallbackDraft && fallbackDraft.movie && fallbackDraft.movie.title) {
      return fallbackDraft.movie.title;
    }
    if (movieStore) {
      const found = movieStore.getMovieById(movieId);
      if (found) return found.title;
    }
    return movieId || 'Selected Movie';
  }

  function resolveTheatreName(theatreId, fallbackDraft) {
    if (fallbackDraft && fallbackDraft.theatre && fallbackDraft.theatre.name) {
      return fallbackDraft.theatre.name;
    }
    const theatresMap = window.MOVIE_MAGIC_DEMO_THEATRES || {};
    for (const list of Object.values(theatresMap)) {
      const match = list.find((t) => t.id === theatreId);
      if (match) return match.name;
    }
    return theatreId || 'Selected Theatre';
  }

  function renderPendingSummary() {
    const seats = Array.isArray(activeDraft.seatIds)
      ? activeDraft.seatIds
      : (activeDraft.seats || []).map((s) => s.seatId);
    const snacks = Array.isArray(activeDraft.snacks) ? activeDraft.snacks : [];

    const ticketAmount = Number(
      activeDraft.ticketAmount ??
        activeDraft.pricing?.ticketAmount ??
        activeDraft.pricing?.ticketSubtotal ??
        activeDraft.totalAmount ??
        0
    );
    const snacksAmount = Number(
      activeDraft.snacksAmount ?? activeDraft.pricing?.snacksAmount ?? 0
    );
    const feesAmount =
      Number(activeDraft.convenienceFee || 0) + Number(activeDraft.taxAmount || 0);
    const totalPayable = Number(activeDraft.totalAmount ?? ticketAmount + snacksAmount + feesAmount);

    summaryStatusPillEl.textContent = activeDraft.status || 'PENDING_PAYMENT';
    summaryDraftIdEl.textContent = activeDraft.bookingDraftId;
    summaryMovieTitleEl.textContent = activeDraft.movieTitle;
    summaryTheatreNameEl.textContent = activeDraft.theatreName;
    summaryDateShowtimeEl.textContent = `${activeDraft.date} • ${activeDraft.showtime}`;
    summarySeatsEl.textContent = seats.join(', ');

    if (summarySnacksListEl) {
      if (snacks.length === 0) {
        summarySnacksListEl.innerHTML = '<span class="summary-snacks-empty">No snacks added</span>';
      } else {
        summarySnacksListEl.innerHTML = snacks
          .map(
            (s) =>
              `<div class="summary-snack-line"><span>${s.snackName || s.name} &times; ${s.quantity}</span><span>${formatCurrency(s.lineTotal)}</span></div>`
          )
          .join('');
      }
    }

    if (summaryTicketAmountEl) summaryTicketAmountEl.textContent = formatCurrency(ticketAmount);
    if (summarySnacksAmountEl) summarySnacksAmountEl.textContent = formatCurrency(snacksAmount);
    if (summaryFeesAmountEl) {
      summaryFeesAmountEl.textContent = feesAmount > 0 ? formatCurrency(feesAmount) : '₹0';
    }
    summaryTotalAmountEl.textContent = formatCurrency(totalPayable);

    if (backToSnacksLinkEl && activeDraft.bookingDraftId) {
      backToSnacksLinkEl.href = `snacks.html?bookingDraftId=${encodeURIComponent(activeDraft.bookingDraftId)}`;
    }
  }

  function renderSuccessScreen(verified) {
    stopCountdown();
    const seats = Array.isArray(verified.seatIds) ? verified.seatIds.join(', ') : '';
    const snacks = Array.isArray(verified.snackItems) ? verified.snackItems : [];
    const snacksLabel = snacks.length
      ? snacks.map((s) => `${s.snackName || s.name} × ${s.quantity}`).join(', ')
      : 'None';
    successDetailsGridEl.innerHTML = `
      <div class="detail-kv"><span>Booking Reference</span><strong>${verified.bookingDraftId}</strong></div>
      <div class="detail-kv"><span>Payment Reference</span><strong>${verified.paymentReference}</strong></div>
      <div class="detail-kv"><span>Razorpay Payment ID</span><strong>${verified.razorpayPaymentId || '—'}</strong></div>
      <div class="detail-kv"><span>Razorpay Order ID</span><strong>${verified.razorpayOrderId || '—'}</strong></div>
      <div class="detail-kv"><span>Movie &amp; Theatre</span><strong>${activeDraft.movieTitle} &bull; ${activeDraft.theatreName}</strong></div>
      <div class="detail-kv"><span>Seats &amp; Snacks</span><strong>${seats} &bull; Snacks: ${snacksLabel} (${formatCurrency(verified.totalAmount)})</strong></div>
    `;
    sessionStorage.removeItem(PENDING_BOOKING_KEY);
    try {
      const localList = JSON.parse(localStorage.getItem('movieMagic_localBookings') || '[]');
      const filtered = Array.isArray(localList) ? localList.filter((b) => b.bookingDraftId !== verified.bookingDraftId) : [];
      filtered.unshift({
        bookingDraftId: verified.bookingDraftId,
        movieId: activeDraft.movieId || '',
        movieTitle: activeDraft.movieTitle,
        theatreName: activeDraft.theatreName,
        date: activeDraft.date,
        showtime: activeDraft.showtime,
        seatIds: verified.seatIds || activeDraft.seatIds,
        snackItems: verified.snackItems || activeDraft.snacks || [],
        totalAmount: verified.totalAmount ?? activeDraft.totalAmount,
        status: 'CONFIRMED'
      });
      localStorage.setItem('movieMagic_localBookings', JSON.stringify(filtered.slice(0, 20)));
    } catch {}
    const dlBtn = document.getElementById('downloadTicketBtn');
    if (dlBtn) {
      dlBtn.onclick = () => {
        const seatsStr = (verified.seatIds || activeDraft.seatIds || []).join(', ');
        const html = `<!DOCTYPE html><html><head><meta charset="utf-8"><title>MOVIE MAGIC Ticket</title><style>body{font-family:system-ui,sans-serif;background:#080808;color:#fff;padding:32px}.card{max-width:540px;margin:0 auto;background:#141414;border:2px solid #FFD600;border-radius:14px;padding:26px}.h{color:#FFD600;font-weight:800;font-size:20px;margin-bottom:14px}.r{display:flex;justify-content:space-between;padding:8px 0;border-bottom:1px solid #333}</style></head><body><div class="card"><div class="h">MOVIE MAGIC • BOOKING CONFIRMED</div><div class="r"><span>Booking Ref</span><strong>${verified.bookingDraftId}</strong></div><div class="r"><span>Payment ID</span><strong>${verified.razorpayPaymentId || 'Verified'}</strong></div><div class="r"><span>Movie</span><strong>${activeDraft.movieTitle}</strong></div><div class="r"><span>Theatre</span><strong>${activeDraft.theatreName}</strong></div><div class="r"><span>Showtime</span><strong>${activeDraft.date} • ${activeDraft.showtime}</strong></div><div class="r"><span>Seats</span><strong>${seatsStr}</strong></div><div class="r"><span>Total Paid</span><strong>₹${Number(verified.totalAmount ?? activeDraft.totalAmount ?? 0).toLocaleString('en-IN')}</strong></div></div></body></html>`;
        const blob = new Blob([html], { type: 'text/html;charset=utf-8' });
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `MovieMagic-Ticket-${verified.bookingDraftId}.html`;
        document.body.appendChild(a);
        a.click();
        a.remove();
        URL.revokeObjectURL(url);
      };
    }
    showOnlySection('success');
  }

  function renderExpiredOrCancelled(statusLabel, title, subtitle) {
    stopCountdown();
    expiredStatusPillEl.textContent = statusLabel;
    expiredTitleEl.textContent = title;
    expiredSubtitleEl.textContent = subtitle;
    showOnlySection('expired');
  }

  function renderFailedScreen(message, canRetry) {
    failedReasonTextEl.textContent = message;
    retryPaymentBtn.hidden = !canRetry;
    showOnlySection('failed');
  }

  function stopCountdown() {
    if (countdownInterval) {
      window.clearInterval(countdownInterval);
      countdownInterval = null;
    }
  }

  function startHoldCountdown(expiresIso) {
    stopCountdown();
    if (!expiresIso) {
      holdCountdownTextEl.textContent = '05:00';
      return;
    }
    const targetMs = new Date(expiresIso).getTime();

    const tick = () => {
      const remainingSec = Math.max(0, Math.floor((targetMs - Date.now()) / 1000));
      const mins = String(Math.floor(remainingSec / 60)).padStart(2, '0');
      const secs = String(remainingSec % 60).padStart(2, '0');
      holdCountdownTextEl.textContent = `${mins}:${secs}`;
      if (remainingSec <= 0) {
        stopCountdown();
        refreshBookingStatus();
      }
    };
    tick();
    countdownInterval = window.setInterval(tick, 1000);
  }

  async function loadGatewayConfig() {
    if (!apiClient) return;
    try {
      paymentConfig = await apiClient.fetchPaymentConfig();
      const configured = Boolean(paymentConfig && paymentConfig.razorpayConfigured);
      bannerEl.classList.toggle('is-configured', configured);
      bannerTextEl.textContent = paymentConfig.message || 'Razorpay Test Mode status loaded.';

      if (configured) {
        rzpKeyPreviewEl.textContent = `Public Key: ${paymentConfig.razorpayKeyId}`;
        gatewayUnconfiguredBoxEl.hidden = true;
        payWithRazorpayBtn.disabled = false;
      } else {
        rzpKeyPreviewEl.textContent = `Mode: ${paymentConfig.providerMode || 'TEST_UNCONFIGURED'}`;
        gatewayUnconfiguredBoxEl.hidden = false;
        payWithRazorpayBtn.disabled = false;
      }
    } catch {
      bannerTextEl.textContent =
        'Java backend is offline. Start the Spring Boot server on port 8080 to verify booking holds and Razorpay orders.';
      gatewayUnconfiguredBoxEl.hidden = false;
    }
  }

  async function refreshBookingStatus() {
    if (!activeDraft || !apiClient) return;
    try {
      const serverBooking = await apiClient.request(
        `/bookings/${encodeURIComponent(activeDraft.bookingDraftId)}`,
        { method: 'GET' }
      );
      activeDraft.status = serverBooking.status;
      activeDraft.holdExpiresAt = serverBooking.holdExpiresAt;
      activeDraft.seatIds = serverBooking.seatIds;
      activeDraft.ticketAmount = serverBooking.ticketAmount ?? serverBooking.totalAmount;
      activeDraft.snacksAmount = serverBooking.snacksAmount || 0;
      activeDraft.convenienceFee = serverBooking.convenienceFee || 0;
      activeDraft.taxAmount = serverBooking.taxAmount || 0;
      activeDraft.snacks = serverBooking.snackItems || [];
      activeDraft.totalAmount = serverBooking.totalAmount;

      if (serverBooking.status === 'CONFIRMED') {
        renderSuccessScreen({
          bookingDraftId: serverBooking.bookingDraftId,
          paymentReference: serverBooking.bookingDraftId,
          razorpayPaymentId: 'Verified on Backend',
          razorpayOrderId: 'Confirmed',
          seatIds: serverBooking.seatIds,
          snackItems: serverBooking.snackItems || [],
          totalAmount: serverBooking.totalAmount
        });
        return;
      }
      if (serverBooking.status === 'EXPIRED') {
        sessionStorage.removeItem(PENDING_BOOKING_KEY);
        renderExpiredOrCancelled(
          'EXPIRED',
          'Seat Hold Expired',
          'Your 5-minute temporary seat hold expired before payment verification, and seats were released.'
        );
        return;
      }
      if (serverBooking.status === 'CANCELLED' || serverBooking.status === 'FAILED') {
        sessionStorage.removeItem(PENDING_BOOKING_KEY);
        renderExpiredOrCancelled(
          serverBooking.status,
          'Booking Hold Released',
          'This seat hold was cancelled or released. Select seats again to create a new booking draft.'
        );
        return;
      }

      renderPendingSummary();
      startHoldCountdown(activeDraft.holdExpiresAt);
      showOnlySection('pending');
    } catch (err) {
      if (err.status === 404) {
        renderExpiredOrCancelled(
          'NOT FOUND',
          'Booking Draft Not Found',
          'This booking draft does not exist on the backend. Please select seats again.'
        );
      } else {
        showInlineAlert(err.message || 'Unable to refresh booking status.');
      }
    }
  }

  async function initiateRazorpayPayment() {
    clearInlineAlert();
    if (!activeDraft || !apiClient) return;

    payWithRazorpayBtn.disabled = true;
    try {
      const order = await apiClient.request('/payments/create-order', {
        method: 'POST',
        headers: {
          'Idempotency-Key': `ORD-${activeDraft.bookingDraftId}-${activeDraft.totalAmount || 0}`
        },
        body: JSON.stringify({ bookingDraftId: activeDraft.bookingDraftId })
      });

      activeOrderId = order.razorpayOrderId;

      if (typeof window.Razorpay !== 'function') {
        throw new Error(
          'Razorpay Checkout script failed to load. Check internet connectivity to checkout.razorpay.com.'
        );
      }

      const authUser = apiClient.getCurrentUser();
      const rzp = new window.Razorpay({
        key: order.razorpayKeyId,
        amount: order.amountPaise,
        currency: order.currency || 'INR',
        name: 'MOVIE MAGIC',
        description: `${order.movieTitle} • ${order.seatIds.join(', ')}`,
        order_id: order.razorpayOrderId,
        prefill: authUser
          ? { name: authUser.fullName, email: authUser.email }
          : undefined,
        theme: { color: '#FFD600' },
        handler: async function (response) {
          await verifyPaymentOnBackend(response);
        },
        modal: {
          ondismiss: async function () {
            await handlePaymentFailure('Checkout window was closed before completing payment.', false);
          }
        }
      });

      rzp.on('payment.failed', async function (resp) {
        const desc =
          (resp && resp.error && resp.error.description) ||
          'Razorpay test payment failed.';
        await handlePaymentFailure(desc, false);
      });

      rzp.open();
    } catch (err) {
      showInlineAlert(
        err.message ||
          'Could not initiate Razorpay Test Order. Verify backend Razorpay Test credentials.'
      );
      notify(err.message || 'Payment order creation failed.');
    } finally {
      payWithRazorpayBtn.disabled = false;
    }
  }

  async function verifyPaymentOnBackend(rzpResponse) {
    try {
      const verified = await apiClient.request('/payments/verify', {
        method: 'POST',
        body: JSON.stringify({
          bookingDraftId: activeDraft.bookingDraftId,
          razorpayOrderId: rzpResponse.razorpay_order_id,
          razorpayPaymentId: rzpResponse.razorpay_payment_id,
          razorpaySignature: rzpResponse.razorpay_signature
        })
      });
      renderSuccessScreen(verified);
      notify('Payment verified and booking confirmed!');
    } catch (err) {
      await handlePaymentFailure(
        err.message || 'Backend payment signature verification failed.',
        false
      );
    }
  }

  async function handlePaymentFailure(reason, releaseSeats) {
    if (!activeDraft || !apiClient) {
      renderFailedScreen(reason, false);
      return;
    }
    try {
      const res = await apiClient.request('/payments/fail', {
        method: 'POST',
        body: JSON.stringify({
          bookingDraftId: activeDraft.bookingDraftId,
          razorpayOrderId: activeOrderId,
          reason,
          releaseSeats
        })
      });
      renderFailedScreen(res.message || reason, !res.seatsReleased);
    } catch {
      renderFailedScreen(reason, true);
    }
  }

  async function cancelAndReleaseHold() {
    if (!activeDraft || !apiClient) return;
    cancelAndReleaseBtn.disabled = true;
    try {
      await apiClient.request(`/bookings/${encodeURIComponent(activeDraft.bookingDraftId)}`, {
        method: 'DELETE'
      });
      sessionStorage.removeItem(PENDING_BOOKING_KEY);
      renderExpiredOrCancelled(
        'CANCELLED',
        'Seat Hold Cancelled & Released',
        'Your temporary seat hold was cancelled and the seats are immediately available again.'
      );
      notify('Seat hold cancelled and seats released.');
    } catch (err) {
      showInlineAlert(err.message || 'Unable to release seat hold.');
    } finally {
      cancelAndReleaseBtn.disabled = false;
    }
  }

  document.addEventListener('DOMContentLoaded', async () => {
    const params = new URLSearchParams(window.location.search);
    const sessionDraft = readSessionDraft();
    const draftId = params.get('bookingDraftId') || (sessionDraft && sessionDraft.bookingDraftId);

    if (!draftId) {
      renderExpiredOrCancelled(
        'NO DRAFT',
        'No Active Booking Found',
        'Select a movie, showtime, and seats first before proceeding to payment.'
      );
      await loadGatewayConfig();
      return;
    }

    activeDraft = {
      bookingDraftId: draftId,
      movieTitle: resolveMovieTitle(sessionDraft && sessionDraft.movie && sessionDraft.movie.id, sessionDraft),
      theatreName: resolveTheatreName(sessionDraft && sessionDraft.theatre && sessionDraft.theatre.id, sessionDraft),
      date: (sessionDraft && sessionDraft.date) || '',
      showtime: (sessionDraft && sessionDraft.showtime) || '',
      seatIds: sessionDraft && sessionDraft.seats ? sessionDraft.seats.map((s) => s.seatId) : [],
      ticketAmount:
        (sessionDraft && (sessionDraft.ticketAmount ?? sessionDraft.pricing?.ticketAmount ?? sessionDraft.pricing?.ticketSubtotal)) || 0,
      snacksAmount: (sessionDraft && (sessionDraft.snacksAmount ?? sessionDraft.pricing?.snacksAmount)) || 0,
      convenienceFee: (sessionDraft && (sessionDraft.convenienceFee ?? sessionDraft.pricing?.convenienceFee)) || 0,
      taxAmount: (sessionDraft && (sessionDraft.taxAmount ?? sessionDraft.pricing?.taxAmount)) || 0,
      snacks: (sessionDraft && sessionDraft.snacks) || [],
      totalAmount: sessionDraft && sessionDraft.pricing ? sessionDraft.pricing.totalAmount : 0,
      holdExpiresAt: sessionDraft ? sessionDraft.holdExpiresAt : null,
      status: (sessionDraft && sessionDraft.status) || 'PENDING_PAYMENT'
    };

    await loadGatewayConfig();
    await refreshBookingStatus();

    if (activeDraft.movieTitle && sessionDraft) {
      activeDraft.movieTitle = resolveMovieTitle(sessionDraft.movie && sessionDraft.movie.id, sessionDraft);
      activeDraft.theatreName = resolveTheatreName(sessionDraft.theatre && sessionDraft.theatre.id, sessionDraft);
      if (statePendingEl && !statePendingEl.hidden) {
        renderPendingSummary();
      }
    }

    payWithRazorpayBtn.addEventListener('click', initiateRazorpayPayment);
    refreshBookingStatusBtn.addEventListener('click', refreshBookingStatus);
    cancelAndReleaseBtn.addEventListener('click', cancelAndReleaseHold);
    retryPaymentBtn.addEventListener('click', () => {
      showOnlySection('pending');
      refreshBookingStatus();
    });
  });
})();
