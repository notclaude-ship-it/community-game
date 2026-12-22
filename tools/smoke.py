import os, sys, pygame
os.environ.setdefault("SDL_VIDEODRIVER", "dummy")
pygame.init(); s = pygame.display.set_mode((320, 240))
for _ in range(10): pygame.event.pump(); s.fill((30, 30, 60)); pygame.display.flip()
print("SMOKE_OK"); pygame.quit()
