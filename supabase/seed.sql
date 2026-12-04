insert into public.turfs (id, name, city, area, sports, price_per_hour, rating, distance_km, description, facilities, is_indoor, visual_seed) values
('strike','Strike Arena','Vadodara','Gotri','{FOOTBALL,CRICKET}',800,4.8,2.1,'A competition-grade box arena built for fast five-a-side football and power cricket under professional floodlights.','{Parking,Floodlights,"Changing Room",Washroom,"Drinking Water",Canteen,"Equipment Rental"}',false,0),
('turfx','TurfX Sports Arena','Vadodara','Akota','{FOOTBALL,CRICKET}',700,4.7,3.4,'High-grip synthetic turf with shock-pad flooring and a dedicated players'' lounge.','{Parking,Floodlights,Washroom,"Drinking Water"}',false,1),
('champions','Champions Box','Vadodara','Alkapuri','{FOOTBALL}',900,4.9,4.2,'Premium football box with tournament lighting, digital scoreboard and FIFA-style turf.','{Parking,Floodlights,"Changing Room",Canteen}',false,2),
('goalzone','GoalZone Arena','Ahmedabad','Bodakdev','{FOOTBALL,BASKETBALL}',850,4.6,6.8,'A versatile urban arena for teams who play hard, late into the night.','{Floodlights,Washroom,"Equipment Rental"}',false,3),
('crickethub','The Cricket Hub','Surat','Vesu','{CRICKET}',650,4.5,8.1,'Dedicated cricket nets and full box-cricket pitch with automated scoring.','{Parking,"Drinking Water","Equipment Rental"}',true,4),
('urban','Urban Sports Club','Pune','Baner','{BADMINTON,TENNIS,VOLLEYBALL}',750,4.8,9.6,'Indoor courts and professional surfaces for serious racquet and team sport sessions.','{Parking,"Changing Room",Washroom,Canteen}',true,5)
on conflict (id) do nothing;
