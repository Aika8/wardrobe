// Every screen of the app under its route name (WR-126). A screen task adds one line here.
import type React from 'react';
import { type Route, type ScreenProps } from '../nav.ts';
import { AddItem } from './AddItem.tsx';
import { Avatar } from './Avatar.tsx';
import { Builder } from './Builder.tsx';
import { Calendar } from './Calendar.tsx';
import { Collection } from './Collection.tsx';
import { Home } from './Home.tsx';
import { ItemList } from './ItemList.tsx';
import { ItemScreen } from './ItemScreen.tsx';
import { NewCollection } from './NewCollection.tsx';
import { Sheet } from './Sheet.tsx';
import { ShouldBuy } from './ShouldBuy.tsx';
import { Trip } from './Trip.tsx';
import { Wardrobe } from './Wardrobe.tsx';
import { WearStats } from './WearStats.tsx';

export const ROUTES: Record<string, (p: ScreenProps) => React.JSX.Element> = {
  home: Home,
  list: ItemList,
  item: ItemScreen,
  sheet: Sheet,
  me: Avatar,
  builder: Builder,
  wardrobe: Wardrobe,
  calendar: Calendar,
  buy: ShouldBuy,
  trip: Trip,
  wear: WearStats,
  'collection-new': NewCollection,
  collection: Collection,
  add: AddItem,
};

/** Shown at start and for any unknown route: the home screen (WR-142). */
export const DEFAULT_ROUTE: Route = { name: 'home' };
