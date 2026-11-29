import { Link, Outlet, useLocation } from 'react-router-dom';
import { AppShell, Button, Container, Group, Text } from '@mantine/core';
import { useQueryClient } from '@tanstack/react-query';
import { AdminLogin } from './AdminLogin';
import { setAdminSecret, useAdminSecret } from './adminSession';

const NAV = [
  { to: '/admin/participants', label: 'Teilnehmer' },
  { to: '/admin/pois', label: 'POIs' },
];

// Everything under /admin. Without the secret in memory only the login form is
// shown; the secret is verified server-side on every request.
export function AdminLayout() {
  const secret = useAdminSecret();
  const location = useLocation();
  const queryClient = useQueryClient();

  if (!secret) return <AdminLogin />;

  const logout = () => {
    setAdminSecret(null);
    queryClient.removeQueries({ queryKey: ['admin'] });
  };

  return (
    <AppShell header={{ height: 56 }} padding="md">
      <AppShell.Header>
        <Container size="xl" h="100%">
          <Group h="100%" justify="space-between">
            <Group gap="lg">
              <Text fw={700}>Swipesight · Admin</Text>
              <Group gap="xs">
                {NAV.map((item) => (
                  <Button
                    key={item.to}
                    component={Link}
                    to={item.to}
                    size="compact-md"
                    variant={location.pathname.startsWith(item.to) ? 'light' : 'subtle'}
                  >
                    {item.label}
                  </Button>
                ))}
              </Group>
            </Group>
            <Button variant="subtle" color="gray" size="compact-md" onClick={logout}>
              Abmelden
            </Button>
          </Group>
        </Container>
      </AppShell.Header>
      <AppShell.Main>
        <Container size="xl" pb="xl">
          <Outlet />
        </Container>
      </AppShell.Main>
    </AppShell>
  );
}
