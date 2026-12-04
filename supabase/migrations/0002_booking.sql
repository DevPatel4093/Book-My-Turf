create table public.slot_overrides (
  turf_id text not null references public.turfs on delete cascade,
  day date not null,
  hour int not null check (hour between 0 and 23),
  price int not null check (price between 1 and 1000000),
  state text not null check (state in ('AVAILABLE','BLOCKED')),
  primary key (turf_id, day, hour)
);
create table public.settings (id boolean primary key default true check (id), accept_bookings boolean not null default true);
insert into public.settings default values;

-- turf_id has no foreign key: booking history stays when a venue is removed
create table public.bookings (
  id text primary key,
  user_id uuid not null references public.profiles on delete cascade,
  turf_id text not null,
  turf_name text not null,
  day date not null,
  start_hour int not null,
  duration int not null,
  amount numeric(12,2) not null,
  status text not null default 'CONFIRMED' check (status in ('CONFIRMED','COMPLETED','CANCELLED')),
  customer text not null default 'Player',
  payment_method text not null default 'DEMO_UPI',
  payment_status text not null default 'DEMO_PAID',
  transaction_id text not null default '',
  created_at timestamptz not null default now()
);
create table public.reservations (
  turf_id text not null,
  day date not null,
  hour int not null,
  price int not null,
  booking_id text not null references public.bookings on delete cascade,
  primary key (turf_id, day, hour)
);
create table public.notifications (
  id text primary key,
  user_id uuid not null references public.profiles on delete cascade,
  title text not null,
  message text not null,
  unread boolean not null default true,
  type text not null default 'booking',
  created_at timestamptz not null default now()
);

alter table public.slot_overrides enable row level security;
alter table public.settings enable row level security;
alter table public.bookings enable row level security;
alter table public.reservations enable row level security;
alter table public.notifications enable row level security;
revoke all on public.slot_overrides, public.settings, public.bookings, public.reservations, public.notifications from anon, authenticated;
grant select, insert, update, delete on public.slot_overrides to authenticated;
grant select, update on public.settings to authenticated;
grant select on public.bookings to authenticated;
grant select (turf_id, day, hour, price) on public.reservations to authenticated;
grant select on public.notifications to authenticated;
grant update (unread) on public.notifications to authenticated;

create policy overrides_read on public.slot_overrides for select to authenticated using (public.is_enabled());
create policy overrides_admin on public.slot_overrides for all to authenticated using (public.is_admin()) with check (public.is_admin());
create policy settings_read on public.settings for select to authenticated using (public.is_enabled());
create policy settings_admin on public.settings for update to authenticated using (public.is_admin()) with check (public.is_admin());
create policy bookings_read on public.bookings for select to authenticated
  using (public.is_enabled() and (user_id = auth.uid() or public.is_admin()));
create policy reservations_read on public.reservations for select to authenticated using (public.is_enabled());
create policy notifications_read on public.notifications for select to authenticated using (user_id = auth.uid() and public.is_enabled());
create policy notifications_update on public.notifications for update to authenticated
  using (user_id = auth.uid() and public.is_enabled()) with check (user_id = auth.uid());

create function public.create_booking(p_turf_id text, p_day date, p_start_hour int, p_duration int, p_transaction_id text)
returns public.bookings language plpgsql security definer set search_path = '' as $$
declare
  v_now timestamp := now() at time zone 'Asia/Kolkata';
  v_turf public.turfs;
  v_id text := 'BMT-' || upper(substr(replace(gen_random_uuid()::text, '-', ''), 1, 10));
  v_total int;
  v_booking public.bookings;
begin
  if not public.is_enabled() then raise exception 'Sign in before booking.'; end if;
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

  insert into public.bookings (id, user_id, turf_id, turf_name, day, start_hour, duration, amount, customer, transaction_id)
  values (v_id, auth.uid(), p_turf_id, v_turf.name, p_day, p_start_hour, p_duration, round((v_total + 20) * 1.18, 2),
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

create function public.cancel_booking(p_booking_id text) returns void language plpgsql security definer set search_path = '' as $$
declare v_booking public.bookings;
begin
  select * into v_booking from public.bookings where id = p_booking_id for update;
  if not found or not public.is_enabled() or (v_booking.user_id <> auth.uid() and not public.is_admin())
    then raise exception 'Booking not found.'; end if;
  if v_booking.status = 'CANCELLED' then return; end if;
  if v_booking.status <> 'CONFIRMED' then raise exception 'Only confirmed bookings can be cancelled.'; end if;
  update public.bookings set status = 'CANCELLED' where id = p_booking_id;
  delete from public.reservations where booking_id = p_booking_id;
end $$;

revoke execute on function public.create_booking(text, date, int, int, text), public.cancel_booking(text) from public, anon;
grant execute on function public.create_booking(text, date, int, int, text), public.cancel_booking(text) to authenticated;
