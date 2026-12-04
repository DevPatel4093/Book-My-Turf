create table public.offers (id text primary key, code text not null, detail text not null, active boolean not null default true);
create table public.reviews (
  id text primary key, turf_id text not null, author text not null,
  stars int not null check (stars between 1 and 5), text text not null, published boolean not null default true
);
alter table public.offers enable row level security;
alter table public.reviews enable row level security;
revoke all on public.offers, public.reviews from anon, authenticated;
grant select, insert, update, delete on public.offers, public.reviews to authenticated;
create policy offers_read on public.offers for select to authenticated using (public.is_admin() or (active and public.is_enabled()));
create policy offers_admin on public.offers for all to authenticated using (public.is_admin()) with check (public.is_admin());
create policy reviews_read on public.reviews for select to authenticated using (public.is_admin() or (published and public.is_enabled()));
create policy reviews_admin on public.reviews for all to authenticated using (public.is_admin()) with check (public.is_admin());

create function public.set_user_disabled(p_email text, p_disabled boolean) returns void language plpgsql security definer set search_path = '' as $$
begin
  if not public.is_admin() then raise exception 'Administrator access is required.'; end if;
  update public.profiles set disabled = p_disabled where email = lower(p_email) and id <> auth.uid();
  if not found then raise exception 'User not found.'; end if;
end $$;
revoke execute on function public.set_user_disabled(text, boolean) from public, anon;
grant execute on function public.set_user_disabled(text, boolean) to authenticated;

insert into public.offers (id, code, detail) values ('first', 'FIRSTGAME', '20% off your first game · Demo offer');
