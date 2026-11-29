import '@mantine/core/styles.css';
import '@mantine/notifications/styles.css';
import { MantineProvider } from '@mantine/core';
import { Notifications } from '@mantine/notifications';
import { QueryClientProvider } from '@tanstack/react-query';
import { createBrowserRouter, Navigate, RouterProvider } from 'react-router-dom';
import { createQueryClient } from './api/queryClient';
import { RootLayout } from './routes/RootLayout';
import { Landing } from './routes/Landing';
import { InviteRedeem } from './routes/InviteRedeem';
import { SessionEnded } from './routes/SessionEnded';
import { NotFound } from './routes/NotFound';
import { StudyGate } from './study/StudyGate';
import { AdminLayout } from './admin/AdminLayout';
import { ParticipantDetailPage } from './admin/ParticipantDetailPage';
import { ParticipantsPage } from './admin/ParticipantsPage';
import { PoiMapPage } from './admin/PoiMapPage';
import { RouteTracePage } from './admin/RouteTracePage';
import { theme } from './theme';

const queryClient = createQueryClient();

const router = createBrowserRouter([
  // Admin UI for the colloquium: own layout, not the study shell.
  {
    path: 'admin',
    element: <AdminLayout />,
    children: [
      { index: true, element: <Navigate to="participants" replace /> },
      { path: 'participants', element: <ParticipantsPage /> },
      { path: 'participants/:id', element: <ParticipantDetailPage /> },
      { path: 'routes/:routeId/trace', element: <RouteTracePage /> },
      { path: 'pois', element: <PoiMapPage /> },
    ],
  },
  {
    element: <RootLayout />,
    children: [
      { index: true, element: <Landing /> },
      { path: 'invite/:token', element: <InviteRedeem /> },
      { path: 'study', element: <StudyGate /> },
      { path: 'ended', element: <SessionEnded /> },
      { path: '*', element: <NotFound /> },
    ],
  },
]);

export default function App() {
  return (
    <MantineProvider theme={theme} defaultColorScheme="light">
      <Notifications position="top-right" />
      <QueryClientProvider client={queryClient}>
        <RouterProvider router={router} />
      </QueryClientProvider>
    </MantineProvider>
  );
}
