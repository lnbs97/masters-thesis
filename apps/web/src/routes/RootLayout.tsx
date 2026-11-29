import { useEffect } from 'react';
import { Outlet, useNavigate } from 'react-router-dom';
import { AppShell, Container, Text } from '@mantine/core';
import { onUnauthorized } from '../api/queryClient';

export function RootLayout() {
  const navigate = useNavigate();

  // A dead session is detected inside a query cache callback (outside React);
  // send the participant to the "session ended" page when that happens.
  useEffect(() => onUnauthorized(() => navigate('/ended', { replace: true })), [navigate]);

  return (
    <AppShell header={{ height: 56 }} padding="md">
      <AppShell.Header>
        <Container size="lg" h="100%" style={{ display: 'flex', alignItems: 'center' }}>
          <Text fw={700}>Swipesight-Studie</Text>
        </Container>
      </AppShell.Header>
      <AppShell.Main>
        <Container size="lg" pb="xl">
          <Outlet />
        </Container>
      </AppShell.Main>
    </AppShell>
  );
}
