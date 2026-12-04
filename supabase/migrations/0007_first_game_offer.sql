-- FIRSTGAME: 20% off the turf fee on a player's first booking, applied by the server.
update public.offers set detail = '20% off the turf fee on your first booking' where code = 'FIRSTGAME';

create or replace function public.create_booking(p_turf_id text, p_day date, p_start_hour int, p_duration int, p_transaction_id text)
returns public.bookings language plpgsql security definer set search_path = '' as $$
declare
  v_now timestamp := now() at time zone 'Asia/Kolkata';
  v_turf public.turfs;
  v_id text := 'BMT-' || upper(substr(replace(gen_random_uuid()::text, '-', ''), 1, 10));
  v_total int;
  v_discount numeric := 0;
  v_booking public.bookings;
begin
  if not public.is_enabled() then raise exception 'Sign in before booking.'; end if;
  -- one booking at a time per player, so two requests cannot both count as the first
  perform pg_advisory_xact_lock(hashtext(auth.uid()::text));
  -- a retry after a lost reply must not charge or book twice
  select * into v_booking from public.bookings where user_id = auth.uid() and transaction_id = p_transaction_id;
  if found then
    if v_booking.turf_id = p_turf_id and v_booking.day = p_day and v_booking.start_hour = p_start_hour
       and v_booking.duration = p_duration and v_booking.status = 'CONFIRMED' then return v_booking; end if;
    raise exception 'This payment was already used.';
  end if;
  if p_duration is null or p_duration not between 1 and 4 then raise exception 'Choose 1 to 4 hours.'; end if;
  if p_day is null or p_day < v_now::date or p_day > v_now::date + 6 then raise exception 'Choose a date in the next seven days.'; end if;
  if p_start_hour is null or (p_day = v_now::date and p_start_hour <= extract(hour from v_now)) then raise exception 'This time has already passed.'; end if;
  if p_transaction_id is null or p_transaction_id !~ '^BMT-DEMO-[A-Z0-9]{8}$' then raise exception 'Complete the demo payment first.'; end if;
  if not (select accept_bookings from public.settings) then raise exception 'New bookings are currently paused.'; end if;
  select * into v_turf from public.turfs where id = p_turf_id and active;
  if not found then raise exception 'This turf is not available.'; end if;
  if p_start_hour < v_turf.opening_hour or p_start_hour + p_duration > v_turf.closing_hour then raise exception 'Outside the venue hours.'; end if;
  if exists (select 1 from public.slot_overrides where turf_id = p_turf_id and day = p_day
             and hour >= p_start_hour and hour < p_start_hour + p_duration and state = 'BLOCKED')
    then raise exception 'One of these slots is blocked.'; end if;

  select sum(coalesce(o.price, v_turf.price_per_hour)) into v_total
    from generate_series(p_start_hour, p_start_hour + p_duration - 1) h
    left join public.slot_overrides o on o.turf_id = p_turf_id and o.day = p_day and o.hour = h;

  -- cancelled bookings do not use up the offer
  if exists (select 1 from public.offers where code = 'FIRSTGAME' and active)
     and not exists (select 1 from public.bookings where user_id = auth.uid() and status <> 'CANCELLED')
    then v_discount := round(v_total * 0.2, 2); end if;

  insert into public.bookings (id, user_id, turf_id, turf_name, day, start_hour, duration, amount, customer, transaction_id)
  values (v_id, auth.uid(), p_turf_id, v_turf.name, p_day, p_start_hour, p_duration, round((v_total - v_discount + 20) * 1.18, 2),
          (select name from public.profiles where id = auth.uid()), p_transaction_id)
  returning * into v_booking;

  begin
    insert into public.reservations (turf_id, day, hour, price, booking_id)
    select p_turf_id, p_day, h, coalesce(o.price, v_turf.price_per_hour), v_id
      from generate_series(p_start_hour, p_start_hour + p_duration - 1) h
      left join public.slot_overrides o on o.turf_id = p_turf_id and o.day = p_day and o.hour = h;
  exception when unique_violation then
    raise exception 'Sorry, this slot was just booked by another user.';
  end;

  insert into public.notifications (id, user_id, title, message)
  values (v_id, auth.uid(), 'Booking confirmed', v_turf.name || ' · ' || to_char(p_day, 'FMDD FMMonth YYYY'));
  return v_booking;
end $$;

