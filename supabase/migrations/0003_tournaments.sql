create table public.tournaments (
  id text primary key,
  name text not null check (name <> ''),
  sport text not null,
  city text not null,
  venue text not null,
  event_date date not null,
  registration_deadline date not null,
  team_size int not null check (team_size between 1 and 30),
  max_teams int not null check (max_teams between 2 and 128),
  entry_fee int not null check (entry_fee between 0 and 100000),
  prize_pool int not null check (prize_pool between 0 and 10000000),
  description text not null default '',
  rules text not null default '',
  active boolean not null default true,
  image_urls text[] not null default '{}' check (cardinality(image_urls) <= 4),
  registered_teams int not null default 0,
  check (registration_deadline <= event_date),
  check (registered_teams between 0 and max_teams)
);
create table public.tournament_registrations (
  id text primary key,
  user_id uuid not null references public.profiles on delete cascade,
  tournament_id text not null references public.tournaments on delete cascade,
  tournament_name text not null,
  sport text not null,
  team_name text not null,
  captain_name text not null,
  captain_phone text not null,
  amount int not null,
  transaction_id text not null,
  payment_status text not null default 'DEMO_PAID',
  status text not null default 'CONFIRMED' check (status in ('CONFIRMED','CANCELLED')),
  created_at timestamptz not null default now(),
  unique (user_id, tournament_id)
);
alter table public.tournaments enable row level security;
alter table public.tournament_registrations enable row level security;
revoke all on public.tournaments, public.tournament_registrations from anon, authenticated;
grant select, delete on public.tournaments to authenticated;
-- registered_teams is changed only by the functions below
grant insert (id,name,sport,city,venue,event_date,registration_deadline,team_size,max_teams,entry_fee,prize_pool,description,rules,active,image_urls),
      update (id,name,sport,city,venue,event_date,registration_deadline,team_size,max_teams,entry_fee,prize_pool,description,rules,active,image_urls)
  on public.tournaments to authenticated;
grant select on public.tournament_registrations to authenticated;
create policy tournaments_read on public.tournaments for select to authenticated using (public.is_admin() or (active and public.is_enabled()));
create policy tournaments_admin on public.tournaments for all to authenticated using (public.is_admin()) with check (public.is_admin());
create policy registrations_read on public.tournament_registrations for select to authenticated
  using (public.is_enabled() and (user_id = auth.uid() or public.is_admin()));

create function public.register_tournament(p_tournament_id text, p_team text, p_captain text, p_phone text, p_transaction_id text)
returns public.tournament_registrations language plpgsql security definer set search_path = '' as $$
declare v_t public.tournaments; v_r public.tournament_registrations;
begin
  if not public.is_enabled() then raise exception 'Sign in first.'; end if;
  select * into v_t from public.tournaments where id = p_tournament_id for update;
  if not found or not v_t.active or v_t.registration_deadline < (now() at time zone 'Asia/Kolkata')::date
    then raise exception 'Registration is closed.'; end if;
  if length(trim(coalesce(p_team, ''))) not between 2 and 80 or length(trim(coalesce(p_captain, ''))) not between 2 and 80
    then raise exception 'Enter a team name and captain name.'; end if;
  if length(regexp_replace(coalesce(p_phone, ''), '\D', '', 'g')) not between 10 and 13 then raise exception 'Enter a valid captain phone number.'; end if;
  if p_transaction_id is null or p_transaction_id !~ '^BMT-DEMO-[A-Z0-9]{8}$' then raise exception 'Complete the demo payment first.'; end if;
  if exists (select 1 from public.tournament_registrations where user_id = auth.uid() and tournament_id = p_tournament_id)
    then raise exception 'You have already registered for this tournament.'; end if;
  if v_t.registered_teams >= v_t.max_teams then raise exception 'This tournament is full.'; end if;
  update public.tournaments set registered_teams = registered_teams + 1 where id = p_tournament_id;
  insert into public.tournament_registrations (id, user_id, tournament_id, tournament_name, sport, team_name, captain_name, captain_phone, amount, transaction_id)
  values (auth.uid()::text || '_' || p_tournament_id, auth.uid(), p_tournament_id, v_t.name, v_t.sport, trim(p_team), trim(p_captain), trim(p_phone), v_t.entry_fee, p_transaction_id)
  returning * into v_r;
  return v_r;
end $$;

create function public.set_registration_status(p_id text, p_status text) returns void language plpgsql security definer set search_path = '' as $$
declare v_r public.tournament_registrations;
begin
  if not public.is_admin() then raise exception 'Administrator access is required.'; end if;
  select * into v_r from public.tournament_registrations where id = p_id for update;
  if not found then raise exception 'Registration not found.'; end if;
  if v_r.status = p_status then return; end if;
  -- the capacity check constraint rejects overfilling
  update public.tournaments set registered_teams = registered_teams + case when p_status = 'CONFIRMED' then 1 else -1 end where id = v_r.tournament_id;
  update public.tournament_registrations set status = p_status where id = p_id;
end $$;
revoke execute on function public.register_tournament(text,text,text,text,text), public.set_registration_status(text,text) from public, anon;
grant execute on function public.register_tournament(text,text,text,text,text), public.set_registration_status(text,text) to authenticated;

insert into public.tournaments (id,name,sport,city,venue,event_date,registration_deadline,team_size,max_teams,entry_fee,prize_pool,description,rules) values
('bmt-football-cup','Vadodara Football Cup','FOOTBALL','Vadodara','Strike Arena, Gotri',current_date+21,current_date+18,6,16,1200,25000,'Fast-paced six-a-side football under the lights.','Six players per team. Arrive 30 minutes early.'),
('bmt-cricket-clash','Box Cricket Clash','CRICKET','Vadodara','TurfX Sports Arena, Akota',current_date+28,current_date+25,7,20,1500,35000,'A full day of box cricket and knockout matches.','Seven players per team. Bring a valid photo ID.'),
('bmt-badminton-open','Badminton Doubles Open','BADMINTON','Vadodara','Urban Sports Club',current_date+35,current_date+32,2,32,600,12000,'Doubles brackets for players of every level.','Two players per team. Standard doubles rules apply.'),
('bmt-basketball-jam','3x3 Basketball Jam','BASKETBALL','Vadodara','GoalZone Arena',current_date+42,current_date+39,3,16,900,18000,'Streetball energy and a one-day 3x3 bracket.','Three players per team. Games follow 3x3 rules.');
